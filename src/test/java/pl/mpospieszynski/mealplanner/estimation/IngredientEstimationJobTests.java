package pl.mpospieszynski.mealplanner.estimation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;
import pl.mpospieszynski.mealplanner.catalog.Allergen;
import pl.mpospieszynski.mealplanner.catalog.IngredientService;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.NewNutrition;
import pl.mpospieszynski.mealplanner.catalog.NewRecipe;
import pl.mpospieszynski.mealplanner.catalog.NewRecipeIngredient;
import pl.mpospieszynski.mealplanner.catalog.NutritionService;
import pl.mpospieszynski.mealplanner.catalog.NewProduct;
import pl.mpospieszynski.mealplanner.catalog.ProductService;
import pl.mpospieszynski.mealplanner.catalog.RecipeFilter;
import pl.mpospieszynski.mealplanner.catalog.RecipeMatch;
import pl.mpospieszynski.mealplanner.catalog.RecipeService;
import pl.mpospieszynski.mealplanner.catalog.Store;
import pl.mpospieszynski.mealplanner.catalog.Unit;
import pl.mpospieszynski.mealplanner.ingestion.IngredientImporter;
import pl.mpospieszynski.mealplanner.language.LanguageModel;
import pl.mpospieszynski.mealplanner.language.ModelTask;

/** Rundę uruchamia test, a nie zegar, bo w testach zadanie w tle jest wyłączone. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class IngredientEstimationJobTests {

    private static final String TAHINI = """
            {"food": true, "allergens": ["SESAME"], "foodGroups": [], "energyKcal": 595, "protein": 17, "fat": 53.8,
             "carbohydrates": 11.9, "fibre": 9.3, "alcohol": 0, "gramsPerMillilitre": 1.01, "gramsPerPiece": null}
            """;

    @Autowired
    private IngredientService ingredientService;

    @Autowired
    private IngredientEstimator estimator;

    @Autowired
    private PackageEstimator packageEstimator;

    @Autowired
    private ProductService productService;

    @Autowired
    private IngredientImporter ingredientImporter;

    @Autowired
    private NutritionService nutritionService;

    @Autowired
    private RecipeService recipeService;

    @Autowired
    private JdbcClient jdbcClient;

    @MockitoBean
    private LanguageModel languageModel;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @TempDir
    private Path directory;

    @BeforeEach
    void setUp() {
        float[] vector = new float[1024];
        vector[0] = 1;
        given(embeddingModel.embed(anyString())).willReturn(vector);
        given(languageModel.model()).willReturn("model-testowy");
        given(languageModel.answer(any(), anyString(), eq("pasta tahini"), anyString())).willReturn(TAHINI);
    }

    @AfterEach
    void deleteAll() {
        jdbcClient.sql("delete from recipe").update();
        jdbcClient.sql("delete from product").update();
        jdbcClient.sql("delete from ingredient").update();
    }

    /** Wykryty alergen odrzuca danie, a niewykryty daje ostrzeżenie, bo model może się mylić. */
    @Test
    void savedRecipeGetsAllergensAndNutrition() {
        long recipe = saveRecipe();
        assertThat(searchWithout(Allergen.MILK)).isEmpty();

        runJob();

        assertThat(searchWithout(Allergen.SESAME)).isEmpty();
        assertThat(searchWithout(Allergen.MILK)).singleElement().satisfies(match ->
                assertThat(match.warnings()).singleElement().satisfies(warning -> {
                    assertThat(warning.ingredient()).isEqualTo("pasta tahini");
                    assertThat(warning.allergens()).containsExactly(Allergen.MILK);
                }));
        assertThat(nutritionService.calculate(List.of(recipeService.findById(null, recipe).orElseThrow())).get(recipe)
                .missingIngredients()).isEmpty();
        runJob();
        verify(languageModel, times(1)).answer(any(), anyString(), anyString(), anyString());
    }

    @Test
    void failureDoesNotStopOthersAndIsRepeatedLater() {
        jdbcClient.sql("insert into ingredient (name) values ('awaria'), ('pasta tahini')").update();
        given(languageModel.answer(any(), anyString(), eq("awaria"), anyString())).willThrow(new NonTransientAiException("503"));

        runJob();
        runJob();

        assertThat(ingredientService.findNamesWithUnknownAllergens()).containsExactly("awaria");
        verify(languageModel, times(1)).answer(any(), anyString(), eq("awaria"), anyString());
        jdbcClient.sql("update ingredient set estimate_after = now() where name = 'awaria'").update();
        runJob();
        verify(languageModel, times(2)).answer(any(), anyString(), eq("awaria"), anyString());
        assertThat(jdbcClient.sql("""
                        select estimate_after between now() + interval '19 minutes' and now() + interval '21 minutes'
                        from ingredient where name = 'awaria'
                        """).query(Boolean.class).single()).isTrue();
    }

    @Test
    void dataFromPersonIsNotChanged() {
        jdbcClient.sql("insert into ingredient (name, allergens) values ('pasta tahini', '{NUTS}')").update();

        runJob();
        ingredientService.saveEstimate("pasta tahini", estimator.estimate("pasta tahini"));

        assertThat(allergens()).isEqualTo("{NUTS}");
        assertThat(nutritionService.findIngredientsWithoutNutrition()).containsExactly("pasta tahini");
    }

    @Test
    void importReplacesEstimateButKeepsOthers() throws Exception {
        jdbcClient.sql("insert into ingredient (name) values ('pasta tahini')").update();
        runJob();
        nutritionService.replaceAll(List.of());
        assertThat(nutritionService.findIngredientsWithoutNutrition()).isEmpty();

        Path file = directory.resolve("ingredients.json");
        Files.writeString(file, "[{\"name\": \"pasta tahini\", \"allergens\": [\"SESAME\", \"NUTS\"], \"foodGroups\": []}]");
        ingredientImporter.importFile(file);
        NewNutrition estimate = estimator.estimate("pasta tahini").nutrition();
        nutritionService.replaceAll(List.of(new NewNutrition("pasta tahini", estimate.energyKcal(), estimate.protein(),
                estimate.fat(), estimate.carbohydrates(), estimate.fibre(), null, null, "USDA", "1")));

        assertThat(allergens()).isIn("{SESAME,NUTS}", "{NUTS,SESAME}");
        assertThat(jdbcClient.sql("select estimated_by is null from ingredient").query(Boolean.class).single()).isTrue();
        assertThat(jdbcClient.sql("select source from ingredient_nutrition").query(String.class).single()).isEqualTo("USDA");
    }

    @Test
    void veryLongNameIsNotSentToModel() {
        jdbcClient.sql("insert into ingredient (name) values (repeat('a', 101))").update();

        runJob();

        verify(languageModel, never()).answer(any(), anyString(), anyString(), anyString());
    }

    /** Import z każdego wdrożenia zastępuje produkty, więc szacunek musi go przetrwać, a prawdziwy produkt z pliku wygrać. */
    @Test
    void packageEstimateIsAvailableInBothStoresUntilFileHasProduct() {
        jdbcClient.sql("insert into ingredient (name) values ('pasta tahini')").update();
        givenPackage("{\"sold\": true, \"packageUnit\": \"GRAM\", \"packageAmount\": 300, \"durable\": true}");

        job().estimatePackages();
        assertThat(missingIn(Store.LIDL)).as("najpierw alergeny").containsExactly("pasta tahini");
        runJob();
        job().estimatePackages();
        job().estimatePackages();
        productService.replaceAll(List.of());

        verify(languageModel, times(1)).answer(eq(ModelTask.INGREDIENT_PACKAGE), anyString(), anyString(), anyString());
        for (Store store : Store.values()) {
            assertThat(missingIn(store)).isEmpty();
            assertThat(productService.findByStore(store)).singleElement().satisfies(product -> {
                assertThat(product.name()).isEqualTo("pasta tahini");
                assertThat(product.packageAmount()).isEqualByComparingTo("300");
                assertThat(product.durable()).isTrue();
                assertThat(product.gramsPerMillilitre()).isEqualByComparingTo("1.01");
            });
        }

        productService.replaceAll(List.of(new NewProduct("pasta tahini", Store.LIDL, "Tahini", new BigDecimal(200),
                Unit.GRAM, true, false, null, null)));

        assertThat(productService.findByStore(Store.LIDL)).singleElement()
                .satisfies(product -> assertThat(product.name()).isEqualTo("Tahini"));
        assertThat(missingIn(Store.BIEDRONKA)).containsExactly("pasta tahini");
    }

    @Test
    void productNotSoldInSupermarketIsNotAskedAgain() {
        jdbcClient.sql("insert into ingredient (name, allergens) values ('pasta tahini', '{SESAME}')").update();
        givenPackage("{\"sold\": false, \"packageUnit\": \"GRAM\", \"packageAmount\": 0, \"durable\": false}");

        job().estimatePackages();
        job().estimatePackages();

        verify(languageModel, times(1)).answer(eq(ModelTask.INGREDIENT_PACKAGE), anyString(), anyString(), anyString());
        assertThat(missingIn(Store.LIDL)).containsExactly("pasta tahini");
    }

    private void givenPackage(String answer) {
        given(languageModel.answer(eq(ModelTask.INGREDIENT_PACKAGE), anyString(), eq("pasta tahini"), anyString()))
                .willReturn(answer);
    }

    private List<String> missingIn(Store store) {
        return productService.findIngredientsMissingIn(store);
    }

    private void runJob() {
        job().estimateNew();
    }

    private String allergens() {
        return jdbcClient.sql("select allergens::text from ingredient").query(String.class).single();
    }

    private long saveRecipe() {
        recipeService.saveShared("hummus", new NewRecipe("Hummus", "Zmiksuj.", 10, 2, Set.of(MealType.DINNER),
                List.of(new NewRecipeIngredient("Pasta tahini", new BigDecimal("30"), Unit.GRAM))));
        return jdbcClient.sql("select id from recipe").query(Long.class).single();
    }

    private List<RecipeMatch> searchWithout(Allergen allergen) {
        return recipeService.search(null, "hummus",
                new RecipeFilter(Set.of(allergen), null, null, null, null, null, false), 5);
    }

    private IngredientEstimationJob job() {
        return new IngredientEstimationJob(ingredientService, productService, estimator, packageEstimator);
    }
}
