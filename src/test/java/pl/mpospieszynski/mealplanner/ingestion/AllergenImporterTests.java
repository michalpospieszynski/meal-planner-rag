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

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class AllergenImporterTests {

    @Autowired
    private AllergenImporter importer;

    @Autowired
    private RecipeImporter recipeImporter;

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
        recipeImporter.importFile(Path.of("data/recipes.json"));

        assertThat(importer.importFile(Path.of("data/ingredients.json"))).isEqualTo(75);
        assertThat(ingredientService.findNamesWithUnknownAllergens()).isEmpty();
        assertThat(importer.importFile(Path.of("data/ingredients.json"))).isZero();
    }

    @Test
    void fillsOnlyUnknownAllergens() throws IOException {
        jdbcClient.sql("""
                insert into ingredient (name, allergens)
                values ('masło', null), ('woda', null), ('chleb', '{GLUTEN,SESAME}'), ('ryż', '{}'), ('ser', null)
                """).update();

        int filled = importAllergens("""
                [{"name": " Masło ", "allergens": ["MILK"], "note": "uwaga"}, {"name": "woda", "allergens": []},
                 {"name": "chleb", "allergens": ["GLUTEN"]}, {"name": "ryż", "allergens": ["GLUTEN"]},
                 {"name": "spoza bazy", "allergens": []}]
                """);

        assertThat(filled).isEqualTo(2);
        assertThat(ingredients()).containsExactlyInAnyOrder(
                "masło {MILK}", "woda {}", "chleb {GLUTEN,SESAME}", "ryż {}", "ser ?");
        assertThat(ingredientService.findNamesWithUnknownAllergens()).containsExactly("ser");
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
