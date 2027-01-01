package pl.mpospieszynski.mealplanner.evaluation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;
import pl.mpospieszynski.mealplanner.catalog.RecipeService;
import pl.mpospieszynski.mealplanner.catalog.SearchMode;
import tools.jackson.databind.json.JsonMapper;

/** Osobny kontener z pustą bazą. Runner podmieniony, żeby pomiar nie zaczął się razem z kontekstem. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles("evaluate")
class SearchEvaluationTests {

    private static final Path RECIPES = Path.of("evaluation/search/recipes.json");
    private static final Path INGREDIENTS = Path.of("data/ingredients.json");
    private static final Path QUERIES = Path.of("evaluation/search/queries.json");

    @Autowired
    private SearchEvaluator evaluator;

    @Autowired
    private RecipeService recipeService;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private JdbcClient jdbcClient;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @MockitoBean
    private SearchEvaluationRunner runner;

    @TempDir
    private Path directory;

    /** Wektor zależy tylko od słowa "zupa", więc zupy są najbliżej zapytania o zupę. */
    @BeforeEach
    void setUp() {
        given(embeddingModel.embed(anyString())).willAnswer(call -> {
            float[] vector = new float[1024];
            vector[call.<String>getArgument(0).toLowerCase().contains("zupa") ? 0 : 1] = 1;
            return vector;
        });
        jdbcClient.sql("delete from recipe").update();
    }

    @Test
    void savesReportForRepositoryQueries() throws Exception {
        Path reports = directory.resolve("reports");

        new SearchEvaluationRunner(evaluator, RECIPES, INGREDIENTS, QUERIES, reports, SearchMode.VECTOR, "none", "test:3b", "test-ce",
                "test:1b", true, "Instruct: a\nQuery:")
                .run(new DefaultApplicationArguments());

        assertThat(Files.readString(reports.resolve("vector-test-1b-ingredients.md")))
                .contains("`test:1b`", "tytuł, składniki i opis", "`Instruct: a\\nQuery:`")
                .contains("| część `test` (do raportu) | 18 |", "| część `dev` (do ulepszania) | 26 |")
                .contains("| zupa pomidorowa |", "| sushi | - | - |")
                .doesNotContain("| jajecznica |", "NaN");
    }

    @Test
    void savesFullTextReportWithoutEmbeddingSettings() throws Exception {
        new SearchEvaluationRunner(evaluator, RECIPES, INGREDIENTS, QUERIES, directory, SearchMode.FULL_TEXT, "none", "test:3b", "test-ce", "test:1b", false, "")
                .run(new DefaultApplicationArguments());

        assertThat(Files.readString(directory.resolve("full-text.md")))
                .contains("# Wyszukiwanie pełnotekstowe", "- słowa szukane w: tytule, składnikach i opisie")
                .doesNotContain("test:1b", "embedding");
    }

    @Test
    void savesHybridReportWithSettingsOfBothSearches() throws Exception {
        new SearchEvaluationRunner(
                evaluator, RECIPES, INGREDIENTS, QUERIES, directory, SearchMode.HYBRID, "none", "test:3b", "test-ce", "test:1b", false, "")
                .run(new DefaultApplicationArguments());

        assertThat(Files.readString(directory.resolve("hybrid-test-1b.md")))
                .contains("# Wyszukiwanie hybrydowe (RRF)", "- słowa szukane w: tytule", "`test:1b`");
    }

    @Test
    void savesRerankedReportSeparately() throws Exception {
        new SearchEvaluationRunner(evaluator, RECIPES, INGREDIENTS, QUERIES, directory, SearchMode.HYBRID, "decision",
                "test:3b", "test-ce", "test:1b", false, "")
                .run(new DefaultApplicationArguments());

        assertThat(Files.readString(directory.resolve("hybrid-test-1b-rerank-test-3b.md")))
                .contains("# Wyszukiwanie hybrydowe (RRF) i reranking", "- reranker: `test:3b` (decision)");
    }

    @Test
    void ranksRecipesByImportKey() {
        SearchEvaluator.Result soup = evaluator.evaluate(RECIPES, INGREDIENTS, QUERIES).getFirst();

        assertThat(soup.query().query()).isEqualTo("zupa pomidorowa");
        assertThat(soup.found()).hasSize(20).contains("zupa-pomidorowa-z-ryzem");
        assertThat(soup.topScore()).isEqualTo(1);
    }

    /** Złamany twardy warunek ma ocenę 0, więc filtr nie może odrzucić żadnego ocenionego przepisu. */
    @Test
    void filtersKeepAllGradedRecipes() {
        List<SearchEvaluator.Result> results = evaluator.evaluate(RECIPES, INGREDIENTS, QUERIES);
        Map<Long, String> keys = recipeService.findImportKeys();

        assertThat(results).allSatisfy(result -> {
            EvaluationQuery query = result.query();
            assertThat(recipeService.search(null, query.query(), query.filter(), 70))
                    .extracting(match -> keys.get(match.recipe().id()))
                    .as(query.query())
                    .containsAll(query.grades().keySet());
        });
    }

    /** Zwykłe dane w {@code public} nie mogą się zmienić, a pgvector ma być dostępny bez tego profilu. */
    @Test
    void usesSeparateSchema() {
        evaluator.evaluate(RECIPES, INGREDIENTS, QUERIES);

        assertThat(jdbcClient.sql("select count(*) from evaluation.recipe").query(Integer.class).single())
                .isEqualTo(70);
        assertThat(jdbcClient.sql("select table_name from information_schema.tables where table_schema = 'public'")
                        .query(String.class).list())
                .isEmpty();
        assertThat(jdbcClient.sql("""
                        select n.nspname from pg_extension e join pg_namespace n on n.oid = e.extnamespace
                        where e.extname = 'vector'
                        """).query(String.class).single())
                .isEqualTo("public");
    }

    @Test
    void rejectsDatabaseWithOtherRecipes() {
        evaluator.evaluate(RECIPES, INGREDIENTS, QUERIES);
        // Przepis bez klucza, czyli dodany w aplikacji. Inne przepisy z importu import usuwa sam.
        jdbcClient.sql("""
                insert into recipe (title, instructions, total_time_minutes, servings, meal_types)
                values ('Inny', 'Ugotuj.', 10, 1, '{DINNER}')
                """).update();

        assertThatIllegalStateException().isThrownBy(() -> evaluator.evaluate(RECIPES, INGREDIENTS, QUERIES));
    }

    @Test
    void rejectsGradeOfUnknownRecipe() throws IOException {
        Path queries = Files.writeString(directory.resolve("queries.json"), jsonMapper.writeValueAsString(List.of(
                new EvaluationQuery(1, "simple", "dev", "zupa", null, Map.of("literowka", 3)))));

        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> evaluator.evaluate(RECIPES, INGREDIENTS, queries))
                .withMessageContaining("Query 1");
        assertThat(recipeService.findImportKeys()).isEmpty();
    }
}
