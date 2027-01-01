package pl.mpospieszynski.mealplanner.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Micronutrient;
import pl.mpospieszynski.mealplanner.catalog.MicronutrientAmount;
import pl.mpospieszynski.mealplanner.catalog.NewRecipe;
import pl.mpospieszynski.mealplanner.catalog.NewRecipeIngredient;
import pl.mpospieszynski.mealplanner.catalog.NutritionService;
import pl.mpospieszynski.mealplanner.catalog.Recipe;
import pl.mpospieszynski.mealplanner.catalog.RecipeNutrition;
import pl.mpospieszynski.mealplanner.catalog.RecipeService;
import pl.mpospieszynski.mealplanner.catalog.Unit;

/** Bez {@code @Transactional}, bo sprawdza, czy błędny plik nie zmienia wartości. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class NutritionTests {

    private static final String RICE = """
            {"ingredient": "ryż", "energyKcal": 360, "protein": 7, "fat": 1, "carbohydrates": 79, "fibre": 1.3,
             "micronutrients": {"CALCIUM": 10},
             "source": "USDA", "sourceId": "1", "sourceName": "Rice"}
            """;
    private static final String MILK = """
            {"ingredient": "mleko", "energyKcal": 60, "protein": 3, "fat": 3, "carbohydrates": 5, "fibre": 0,
             "gramsPerMillilitre": 1.03, "micronutrients": {"CALCIUM": 120, "VITAMIN_B12": 0.45}, "source": "USDA", "sourceId": "2"}
            """;
    private static final String EGG = """
            {"ingredient": "jajko", "energyKcal": 140, "protein": 12, "fat": 10, "carbohydrates": 1, "fibre": 0,
             "source": "USDA", "sourceId": "3"}
            """;

    @Autowired
    private NutritionImporter importer;

    @Autowired
    private RecipeImporter recipeImporter;

    @Autowired
    private IngredientImporter ingredientImporter;

    @Autowired
    private NutritionService nutritionService;

    @Autowired
    private RecipeService recipeService;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @TempDir
    private Path directory;

    @BeforeEach
    void setUp() {
        given(embeddingModel.embed(anyString())).willReturn(new float[1024]);
    }

    @AfterEach
    void deleteAll() {
        jdbcClient.sql("delete from recipe").update();
        jdbcClient.sql("delete from ingredient").update();
    }

    @Test
    void repositoryFilesGivePlausibleValuesForEveryRecipe() {
        recipeImporter.importFile(Path.of("evaluation/search/recipes.json"));
        ingredientImporter.importFile(Path.of("data/ingredients.json"));

        assertThat(importer.importFile(Path.of("data/nutrition.json")).skipped()).isEmpty();

        assertThat(nutritionService.findIngredientsWithoutNutrition()).isEmpty();
        List<Recipe> recipes = jdbcClient.sql("select id from recipe").query(Long.class).list().stream()
                .map(id -> recipeService.findById(null, id).orElseThrow()).toList();
        assertThat(recipes).hasSize(70);
        assertThat(nutritionService.calculate(recipes).values())
                .allSatisfy(nutrition -> assertThat(nutrition.missingIngredients()).isEmpty())
                .extracting(RecipeNutrition::perServing)
                .allSatisfy(serving -> assertThat(serving.energyKcal()).isBetween(100.0, 1200.0));
    }

    @Test
    void calculatesServingFromGramsMillilitresAndPieces() throws IOException {
        insertIngredients();
        importNutrition(RICE, MILK, EGG);

        // 200 g ryżu, 100 ml (103 g) mleka i 2 jajka po 50 g, na 2 porcje.
        assertThat(nutritionOf(saveRecipe())).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {
                  "perServing": {"energyKcal": 461.0, "protein": 14.5, "fat": 7.5, "carbohydrates": 82.1, "fibre": 1.3},
                  "missingIngredients": []
                }
                """);
    }

    /** Na porcję: 100 g ryżu i 51,5 g mleka. Jajko nie ma tych wartości, a ryż nie ma witaminy B12. */
    @Test
    void sumsKnownMicronutrientsAndNamesIngredientsWithoutValue() throws IOException {
        insertIngredients();
        importNutrition(RICE, MILK, EGG);
        Recipe recipe = recipeService.findById(null, saveRecipe()).orElseThrow();

        Map<Micronutrient, MicronutrientAmount> amounts =
                nutritionService.calculateMicronutrients(List.of(recipe)).get(recipe.id());

        assertThat(amounts).containsOnlyKeys(Micronutrient.values());
        assertThat(amounts.get(Micronutrient.CALCIUM).value()).isCloseTo(71.8, within(1e-9));
        assertThat(amounts.get(Micronutrient.CALCIUM).missingIngredients()).containsExactly("jajko");
        assertThat(amounts.get(Micronutrient.VITAMIN_B12).value()).isCloseTo(0.23175, within(1e-9));
        assertThat(amounts.get(Micronutrient.VITAMIN_B12).missingIngredients()).containsExactly("ryż", "jajko");
        assertThat(amounts.get(Micronutrient.IRON))
                .isEqualTo(new MicronutrientAmount(0, List.of("ryż", "mleko", "jajko")));
    }

    @Test
    void namesMissingIngredientsInsteadOfUnderstatingValues() throws IOException {
        insertIngredients();
        long recipe = saveRecipe();
        importNutrition(RICE, MILK.replace("\"gramsPerMillilitre\": 1.03,", ""));

        assertThat(nutritionOf(recipe)).hasStatusOk().bodyJson()
                .isStrictlyEqualTo("{\"perServing\": null, \"missingIngredients\": [\"mleko\", \"jajko\"]}");
        assertThat(nutritionOf(recipe + 1)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', quoteCharacter = '`', value = {
            "360; 901", "360; -1", "79; 101", "\"fat\": 1,; ``", "\"USDA\"; \"\"", "\"CALCIUM\": 10; \"CALCIUM\": -1",
            "\"CALCIUM\": 10; \"CALCIUM\": null", "\"CALCIUM\": 10; \"WAPŃ\": 10", "\"sourceName\"; \"sourceName\""})
    void invalidOrDuplicatedEntryKeepsPreviousValues(String valid, String invalid) throws IOException {
        insertIngredients();
        importNutrition(MILK, RICE);

        assertThatThrownBy(() -> importNutrition(RICE, RICE.replace(valid, invalid))).isInstanceOf(RuntimeException.class);

        assertThat(nutritionService.findIngredientsWithoutNutrition()).containsExactly("jajko");
    }

    @Test
    void reportsUnknownIngredientAndReplacesPreviousValues() throws IOException {
        insertIngredients();
        importNutrition(RICE, MILK);

        assertThat(importNutrition(EGG, RICE.replace("ryż", "spoza bazy")).skipped()).hasSize(1);

        assertThat(nutritionService.findIngredientsWithoutNutrition()).containsExactly("mleko", "ryż");
    }

    @Test
    void mergingIngredientsKeepsValuesOfTargetOrTakesThemFromDuplicate() throws IOException {
        insertIngredients();
        importNutrition(RICE, MILK);

        merge("ryż", "jajko");
        merge("mleko", "jajko");

        assertThat(jdbcClient.sql("""
                        select i.name || ' ' || n.source_id
                        from ingredient_nutrition n join ingredient i on i.id = n.ingredient_id
                        """).query(String.class).list())
                .containsExactly("jajko 1");
    }

    private void merge(String duplicate, String target) {
        long id = jdbcClient.sql("select id from ingredient where name = :name").param("name", target)
                .query(Long.class).single();
        assertThat(mvc.put().uri("/api/ingredients/{id}/aliases/{alias}", id, duplicate)).hasStatus2xxSuccessful();
    }

    private void insertIngredients() {
        jdbcClient.sql("""
                insert into ingredient (name, grams_per_piece) values ('ryż', null), ('mleko', null), ('jajko', 50)
                """).update();
    }

    private long saveRecipe() {
        return recipeService.saveShared(null, new NewRecipe("Ryż z jajkiem", "Ugotuj.", 20, 2, Set.of(MealType.DINNER), List.of(
                new NewRecipeIngredient("ryż", new BigDecimal(200), Unit.GRAM),
                new NewRecipeIngredient("mleko", new BigDecimal(100), Unit.MILLILITRE),
                new NewRecipeIngredient("jajko", new BigDecimal(2), Unit.PIECE)))).id();
    }

    private MvcTestResult nutritionOf(long recipeId) {
        return mvc.get().uri("/api/recipes/{id}/nutrition", recipeId).exchange();
    }

    private NutritionImporter.Report importNutrition(String... entries) throws IOException {
        return importer.importFile(
                Files.writeString(directory.resolve("nutrition.json"), "[" + String.join(",", entries) + "]"));
    }
}
