package pl.mpospieszynski.mealplanner.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;
import pl.mpospieszynski.mealplanner.catalog.IngredientService;
import pl.mpospieszynski.mealplanner.catalog.ProductService;
import pl.mpospieszynski.mealplanner.catalog.Store;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class IngredientImporterTests {

    @Autowired
    private IngredientImporter importer;

    @Autowired
    private RecipeImporter recipeImporter;

    @Autowired
    private ProductImporter productImporter;

    @Autowired
    private ProductService productService;

    @Autowired
    private IngredientService ingredientService;

    @Autowired
    private JdbcClient jdbcClient;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @TempDir
    private Path directory;

    @Test
    void repositoryFileCoversAllIngredientsOfRepositoryRecipes() {
        given(embeddingModel.embed(anyString())).willReturn(new float[1024]);
        recipeImporter.importFile(Path.of("evaluation/search/recipes.json"));

        assertThat(importer.importFile(Path.of("data/ingredients.json"))).isEqualTo(178);
        assertThat(ingredientService.findNamesWithUnknownAllergens()).isEmpty();
        assertThat(jdbcClient.sql("select name from ingredient where food_groups is null").query(String.class).list())
                .isEmpty();
        assertThat(importer.importFile(Path.of("data/ingredients.json"))).isZero();
    }

    /** Kryterium etapu 2. Wodę bierzemy z kranu, a owoców liofilizowanych sklepy nie mają na stałe. */
    @Test
    void allAmountsInRepositoryRecipesCanBeConvertedToPackages() {
        given(embeddingModel.embed(anyString())).willReturn(new float[1024]);
        recipeImporter.importFile(Path.of("evaluation/search/recipes.json"));
        importer.importFile(Path.of("data/ingredients.json"));
        assertThat(productImporter.importFile(Path.of("data/products.json")).skipped()).isEmpty();

        for (Store store : Store.values()) {
            assertThat(productService.findIngredientsMissingIn(store)).containsExactlyInAnyOrder(
                    "woda", "jagody liofilizowane", "maliny liofilizowane", "mango liofilizowane", "truskawki liofilizowane");
            assertThat(productService.findIngredientsNotConvertibleIn(store)).isEmpty();
        }
    }

    @Test
    void addsMissingIngredientsAndFillsOnlyUnknownAllergens() throws IOException {
        jdbcClient.sql("""
                insert into ingredient (name, allergens)
                values ('masło', null), ('woda', null), ('chleb', '{GLUTEN,SESAME}'), ('ryż', '{}'), ('ser', null)
                """).update();

        int filled = importAllergens("""
                [{"name": " Masło ", "allergens": ["MILK"], "note": "uwaga"}, {"name": "woda", "allergens": []},
                 {"name": "chleb", "allergens": ["GLUTEN"]}, {"name": "ryż", "allergens": ["GLUTEN"]},
                 {"name": "spoza bazy", "allergens": []}]
                """);

        assertThat(filled).isEqualTo(3);
        assertThat(ingredients()).containsExactlyInAnyOrder(
                "masło {MILK}", "woda {}", "chleb {GLUTEN,SESAME}", "ryż {}", "ser ?", "spoza bazy {}");
        assertThat(ingredientService.findNamesWithUnknownAllergens()).containsExactly("ser");
    }

    @Test
    void fillsOnlyUncheckedPossibleAllergens() throws IOException {
        jdbcClient.sql("""
                insert into ingredient (name, allergens, possible_allergens)
                values ('chleb', '{GLUTEN}', null), ('woda', null, null), ('masło', '{MILK}', '{NUTS}')
                """).update();

        importAllergens("""
                [{"name": "chleb", "allergens": ["GLUTEN"], "possibleAllergens": ["MILK"]},
                 {"name": "woda", "allergens": []}, {"name": "masło", "allergens": ["MILK"]}]
                """);

        assertThat(jdbcClient.sql("select name || ' ' || possible_allergens::text from ingredient")
                        .query(String.class).list())
                .containsExactlyInAnyOrder("chleb {MILK}", "woda {}", "masło {NUTS}");
    }

    @Test
    void fillsOnlyUnknownFoodGroups() throws IOException {
        jdbcClient.sql("""
                insert into ingredient (name, food_groups) values ('schab', null), ('woda', null), ('feta', '{CHEESE}')
                """).update();

        importAllergens("""
                [{"name": "schab", "allergens": [], "foodGroups": ["MEAT"]}, {"name": "woda", "allergens": []},
                 {"name": "feta", "allergens": ["MILK"], "foodGroups": []}]
                """);

        assertThat(jdbcClient.sql("select name || ' ' || coalesce(food_groups::text, '?') from ingredient")
                        .query(String.class).list())
                .containsExactlyInAnyOrder("schab {MEAT}", "woda ?", "feta {CHEESE}");
    }

    @Test
    void stapleChangesOnlyWhenGiven() throws IOException {
        jdbcClient.sql("""
                insert into ingredient (name, staple) values ('cebula', false), ('mleko', true), ('feta', true)
                """).update();

        importAllergens("""
                [{"name": "cebula", "allergens": [], "staple": true}, {"name": "mleko", "allergens": ["MILK"]},
                 {"name": "feta", "allergens": ["MILK"], "staple": false}]
                """);

        assertThat(jdbcClient.sql("select name from ingredient where staple").query(String.class).list())
                .containsExactlyInAnyOrder("cebula", "mleko");
    }

    @Test
    void gramsPerPieceFromFileReplacesPreviousValue() throws IOException {
        jdbcClient.sql("insert into ingredient (name, allergens) values ('cebula', '{}'), ('woda', '{}')").update();

        importAllergens("[{\"name\": \"cebula\", \"allergens\": [], \"gramsPerPiece\": 100}]");
        importAllergens("""
                [{"name": "cebula", "allergens": [], "gramsPerPiece": 120.5}, {"name": "woda", "allergens": []}]
                """);

        assertThat(jdbcClient.sql("select name || ' ' || coalesce(grams_per_piece::text, '-') from ingredient")
                        .query(String.class).list())
                .containsExactlyInAnyOrder("cebula 120.50", "woda -");
    }

    @Test
    void doesNotUseAllergensOfAlias() throws IOException {
        jdbcClient.sql("""
                with flour as (insert into ingredient (name) values ('mąka') returning id)
                insert into ingredient_alias (name, ingredient_id) select 'mąka ryżowa', id from flour
                """).update();

        assertThat(importAllergens("""
                [{"name": "mąka ryżowa", "allergens": []}]
                """)).isZero();
        assertThat(ingredients()).containsExactly("mąka ?");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"name\": \"woda\"}",
            "{\"name\": \"woda\", \"allergens\": null}",
            "{\"name\": \"woda\", \"allergens\": [null]}",
            "{\"name\": \"woda\", \"allergens\": [\"MLEKO\"]}",
            "{\"name\": \"woda\", \"allergens\": [], \"gramsPerPiece\": 0}",
            "{\"name\": \"woda\", \"allergens\": [], \"possibleAllergens\": [\"MLEKO\"]}",
            "{\"name\": \" \", \"allergens\": []}",
            "{\"name\": \"masło\", \"allergens\": []}"})
    void oneInvalidEntryRejectsWholeFile(String invalid) {
        jdbcClient.sql("insert into ingredient (name) values ('masło'), ('woda')").update();

        assertThatThrownBy(() -> importAllergens("[{\"name\": \"masło\", \"allergens\": [\"MILK\"]}, " + invalid + "]"))
                .isInstanceOf(RuntimeException.class);
        assertThat(ingredients()).containsExactlyInAnyOrder("masło ?", "woda ?");
    }

    private int importAllergens(String json) throws IOException {
        return importer.importFile(Files.writeString(directory.resolve("ingredients.json"), json));
    }

    private List<String> ingredients() {
        return jdbcClient.sql("select name || ' ' || coalesce(allergens::text, '?') from ingredient")
                .query(String.class).list();
    }
}
