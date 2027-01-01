package pl.mpospieszynski.mealplanner.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.BDDMockito.given;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.ResourceAccessException;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;

/** Bez {@code @Transactional}, bo każdy przepis zapisuje się w osobnej transakcji. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class RecipeImporterTests {

    private static final String OMELETTE = """
            {"key": "omlet", "title": "Omlet", "instructions": "Usmaż.", "totalTimeMinutes": 10, "servings": 1,
             "mealTypes": ["BREAKFAST"], "ingredients": [
               {"name": "jajko", "amount": 3, "unit": "PIECE"}, {"name": "masło", "amount": 10, "unit": "GRAM"}]}
            """;

    @Autowired
    private RecipeImporter importer;

    @Autowired
    private JdbcClient jdbcClient;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @TempDir
    private Path directory;

    @BeforeEach
    void setUp() {
        given(embeddingModel.embed(anyString())).willReturn(new float[1024]);
    }

    @AfterEach
    void deleteRecipes() {
        jdbcClient.sql("delete from recipe").update();
        jdbcClient.sql("delete from ingredient").update();
    }

    @ParameterizedTest
    @CsvSource({"data/recipes.json, 0", "evaluation/search/recipes.json, 70"})
    void repositoryFileIsValidAndCanBeImportedTwice(Path file, int expectedRecipes) {
        assertThat(importer.importFile(file).errors()).isEmpty();
        long recipes = count("recipe");
        long ingredients = count("recipe_ingredient");
        assertThat(importer.importFile(file).saved()).isEqualTo((int) recipes);

        assertThat(recipes).isEqualTo(expectedRecipes);
        assertThat(count("recipe")).isEqualTo(recipes);
        assertThat(count("recipe_ingredient")).isEqualTo(ingredients);
        assertThat(count("recipe_embedding")).isEqualTo(recipes);
    }

    @Test
    void changedRecipeIsReplacedAndKeepsId() throws IOException {
        importRecipes(OMELETTE);
        long id = jdbcClient.sql("select id from recipe").query(Long.class).single();

        importRecipes("""
                {"key": "omlet", "title": "Omlet z serem", "instructions": "Usmaż z serem.", "totalTimeMinutes": 12,
                 "servings": 2, "mealTypes": ["DINNER"], "ingredients": [{"name": "ser", "amount": 50, "unit": "GRAM"}]}
                """);

        assertThat(jdbcClient.sql("""
                        select id || ' ' || title || ' ' || instructions || ' ' || total_time_minutes || ' ' || servings
                               || ' ' || meal_types::text
                        from recipe
                        """).query(String.class).list())
                .containsExactly(id + " Omlet z serem Usmaż z serem. 12 2 {DINNER}");
        assertThat(jdbcClient.sql("select i.name from recipe_ingredient join ingredient i on i.id = ingredient_id")
                        .query(String.class).list())
                .containsExactly("ser");
    }

    @Test
    void recipesMissingFromFileAreDeletedButUserRecipesStay() throws IOException {
        jdbcClient.sql("""
                insert into recipe (title, instructions, total_time_minutes, servings, meal_types)
                values ('Dodany w aplikacji', 'Ugotuj.', 10, 1, '{DINNER}')
                """).update();
        importRecipes(OMELETTE, OMELETTE.replace("omlet", "zupa").replace("Omlet", "Zupa"));

        assertThat(importRecipes(OMELETTE).deleted()).isEqualTo(1);
        assertThat(titles()).containsExactlyInAnyOrder("Dodany w aplikacji", "Omlet");

        assertThat(importRecipes().deleted()).isEqualTo(1);
        assertThat(titles()).containsExactly("Dodany w aplikacji");
    }

    @Test
    void invalidFileDeletesNothing() throws IOException {
        importRecipes(OMELETTE);

        assertThat(importRecipes("{\"key\": \"pusty\"}").deleted()).isZero();

        assertThat(titles()).containsExactly("Omlet");
    }

    @Test
    void invalidRecipesAreSkippedAndReported() throws IOException {
        RecipeImporter.Report report = importRecipes(
                "{\"title\": \"Bez klucza\"}",
                "{\"key\": \"pusty\"}",
                OMELETTE.replace("omlet", "jednostka").replace("PIECE", "SZKLANKA"),
                "null",
                OMELETTE,
                OMELETTE);

        assertThat(report.saved()).isEqualTo(1);
        assertThat(report.errors()).hasSize(5);
        assertThat(report.errors().get(0)).contains("recipe 1", "missing key");
        assertThat(report.errors().get(1)).contains("recipe 2 (pusty)", "title", "ingredients");
        assertThat(report.errors().get(2)).contains("recipe 3 (jednostka)", "SZKLANKA");
        assertThat(report.errors().get(3)).contains("recipe 4", "missing key");
        assertThat(report.errors().get(4)).contains("recipe 6 (omlet)", "duplicate key");
        assertThat(count("recipe")).isEqualTo(1);
    }

    @Test
    void modelFailureStopsImportAndKeepsSavedRecipes() throws IOException {
        given(embeddingModel.embed(contains("Zupa"))).willThrow(new ResourceAccessException("connection refused"));
        String soup = OMELETTE.replace("omlet", "zupa").replace("Omlet", "Zupa");

        assertThatExceptionOfType(ResourceAccessException.class).isThrownBy(() -> importRecipes(OMELETTE, soup));

        assertThat(jdbcClient.sql("select import_key from recipe").query(String.class).list()).containsExactly("omlet");
    }

    @Test
    void fileMustContainArray() throws IOException {
        Path file = Files.writeString(directory.resolve("recipe.json"), OMELETTE);

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> importer.importFile(file));
    }

    private RecipeImporter.Report importRecipes(String... recipes) throws IOException {
        return importer.importFile(
                Files.writeString(directory.resolve("recipes.json"), "[" + String.join(",", recipes) + "]"));
    }

    private List<String> titles() {
        return jdbcClient.sql("select title from recipe").query(String.class).list();
    }

    private long count(String table) {
        return jdbcClient.sql("select count(*) from " + table).query(Long.class).single();
    }
}
