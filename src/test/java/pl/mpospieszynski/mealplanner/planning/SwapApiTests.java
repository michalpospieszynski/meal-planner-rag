package pl.mpospieszynski.mealplanner.planning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.ParameterizedTest;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.NewRecipe;
import pl.mpospieszynski.mealplanner.catalog.NewRecipeIngredient;
import pl.mpospieszynski.mealplanner.catalog.RecipeService;
import pl.mpospieszynski.mealplanner.catalog.Unit;

/** Plan na 2 dni, same kolacje. Zmieniamy kolację pierwszego dnia, a druga zostaje. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SwapApiTests {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private RecipeService recipeService;

    @Autowired
    private JdbcClient jdbcClient;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    private long risotto;
    private long salad;

    @BeforeEach
    void setUp() {
        float[] embedding = new float[1024];
        embedding[0] = 1;
        given(embeddingModel.embed(anyString())).willReturn(embedding);
        jdbcClient.sql("""
                insert into ingredient (name, allergens, possible_allergens) values
                    ('dynia', '{}', '{}'), ('feta', '{MILK}', '{}'), ('tofu', '{SOYBEANS}', '{}'), ('ryż', '{}', '{}')
                """).update();
        jdbcClient.sql("""
                insert into product (ingredient_id, store, name, package_amount, package_unit, durable, estimated)
                select id, store, name, 200, 'GRAM', name = 'ryż', false
                from ingredient cross join (values ('LIDL'), ('BIEDRONKA')) stores (store)
                where name <> 'tofu' or store = 'BIEDRONKA'
                """).update();
        risotto = save("Risotto", "ryż");
        salad = save("Sałatka z dynią", "dynia");
    }

    @Test
    void changesOnlyChosenMealAndRecalculatesShopping() {
        long soup = save("Zupa z dyni", "dynia");
        save("Ryż z fetą", "ryż", "feta");

        // Zupa zużywa drugie pół dyni z sałatki, więc nie zostają resztki.
        assertThat(swap("LIDL", "", risotto, salad)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {
                  "store": "LIDL",
                  "meals": [
                    {"day": 1, "type": "DINNER", "recipe": {"id": %d}},
                    {"day": 2, "type": "DINNER", "recipe": {"id": %d}}
                  ],
                  "shoppingList": [{"product": {"ingredient": "dynia"}, "packages": 1}],
                  "sharedProducts": [{"ingredient": "dynia", "recipes": ["Zupa z dyni", "Sałatka z dynią"]}],
                  "leftovers": [],
                  "wastedPackages": 0.0
                }
                """.formatted(soup, salad));
    }

    /** W obu daniach jest po 50 g składnika na osobę. Fety brakuje w danych, więc dzień z nią nie ma sumy. */
    @Test
    void givesNutritionOfEachDayPerPerson() {
        jdbcClient.sql("""
                insert into ingredient_nutrition
                    (ingredient_id, energy_kcal, protein, fat, carbohydrates, fibre, source, source_id)
                select id, 26, 1, 0.1, 6, 0.5, 'USDA', '1' from ingredient where name = 'dynia'
                """).update();
        save("Ryż z fetą", "ryż", "feta");

        assertThat(swap("LIDL", "", risotto, salad)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {
                  "nutrition": [
                    {"day": 1, "people": null,
                     "meals": {"DINNER": {"people": null, "missingIngredients": ["ryż", "feta"]}}},
                    {"day": 2,
                     "people": [{"energyKcal": 13.0, "protein": 0.5, "fat": 0.1, "carbohydrates": 3.0, "fibre": 0.3},
                                {"energyKcal": 13.0}],
                     "meals": {"DINNER": {"people": [{"energyKcal": 13.0}, {"energyKcal": 13.0}], "missingIngredients": []}}}
                  ]
                }
                """);
    }

    /** Kolacja to 35% z 1000 kcal, a zwykła porcja ma 280 kcal, więc rośnie do 1,25. Druga osoba nie ma celu. */
    @Test
    void targetScalesPortionsShoppingAndNutrition() {
        jdbcClient.sql("""
                insert into ingredient_nutrition
                    (ingredient_id, energy_kcal, protein, fat, carbohydrates, fibre, calcium, source, source_id)
                select id, 560, 10, 0, 0, 0, 100, 'USDA', '1' from ingredient where name = 'dynia'
                """).update();
        save("Zupa z dyni", "dynia");

        assertThat(swap("LIDL", "\"targets\": [{\"energyKcal\": 1000}, null],", risotto, salad))
                .hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {
                  "meals": [{"day": 1, "portions": [1.25, 1.0]}, {"day": 2, "portions": [1.25, 1.0]}],
                  "shoppingList": [{"product": {"ingredient": "dynia"}, "packages": 2}],
                  "leftovers": [{"ingredient": "dynia", "amount": 175}],
                  "nutrition": [{"day": 1, "people": [{"energyKcal": 350.0, "protein": 6.3}, {"energyKcal": 280.0}],
                                 "micronutrients": [
                                   {"name": "CALCIUM", "unit": "mg", "dailyIntake": 800.0, "people": [62.5, 50.0],
                                    "missingIngredients": []},
                                   {"name": "IRON", "people": [0.0, 0.0], "missingIngredients": ["dynia"]},
                                   {}, {}, {}, {}, {}, {}]},
                                {"day": 2}]
                }
                """);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "[{\"energyKcal\": 100}, null]", "[{\"protein\": 100}, null]", "[{\"energyKcal\": 2000}]"})
    void rejectsWrongTargets(String targets) {
        assertThat(swap("LIDL", "\"targets\": " + targets + ",", risotto, salad)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void doesNotProposeRejectedRecipes() {
        long soup = save("Zupa z dyni", "dynia");
        long feta = save("Ryż z fetą", "ryż", "feta");

        assertThat(swapRejecting(soup, risotto, salad)).hasStatusOk().bodyJson()
                .extractingPath("$.meals[0].recipe.id").asNumber().isEqualTo((int) feta);
    }

    @Test
    void newRecipeFollowsRestrictionsOfRequest() {
        save("Ryż z fetą", "ryż", "feta");

        assertThat(swap("LIDL", "\"withoutAllergens\": [\"MILK\"],", risotto, salad))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void keepsMainStoreAndUsesSecondOnlyWhenNecessary() {
        save("Ryż z tofu", "ryż", "tofu");

        assertThat(swap("BIEDRONKA", "", risotto, salad)).hasStatusOk().bodyJson()
                .extractingPath("$.secondStore").isNull();
        assertThat(swap("LIDL", "", risotto, salad)).hasStatusOk().bodyJson()
                .isLenientlyEqualTo("{\"store\": \"LIDL\", \"secondStore\": \"BIEDRONKA\"}");
    }

    @Test
    void refusesWhenKeptRecipeBreaksRequest() {
        long feta = save("Ryż z fetą", "ryż", "feta");

        assertThat(swap("LIDL", "\"withoutAllergens\": [\"MILK\"],", risotto, feta)).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void rejectsIncompletePlan() {
        assertThat(swap("LIDL", "", risotto)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(swap("LIDL", "\"withoutAlergens\": [\"MILK\"],", risotto, salad)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private MvcTestResult swap(String store, String filter, long... recipeIds) {
        return swap(store, filter, "", recipeIds);
    }

    private MvcTestResult swapRejecting(long rejected, long... recipeIds) {
        return swap("LIDL", "", ", \"rejectedRecipeIds\": [" + rejected + "]", recipeIds);
    }

    /** {@code recipeIds} to kolacje kolejnych dni. */
    private MvcTestResult swap(String store, String filter, String rejected, long... recipeIds) {
        StringBuilder meals = new StringBuilder();
        for (int i = 0; i < recipeIds.length; i++) {
            meals.append(i == 0 ? "" : ", ")
                    .append("{\"day\": %d, \"type\": \"DINNER\", \"recipeId\": %d}".formatted(i + 1, recipeIds[i]));
        }
        return mvc.post().uri("/api/plans/swaps").contentType(MediaType.APPLICATION_JSON).content("""
                {
                  "request": {%s "query": "coś dobrego", "days": 2, "people": 2, "meals": ["DINNER"]},
                  "store": "%s", "meals": [%s], "swap": {"day": 1, "type": "DINNER"}%s
                }
                """.formatted(filter, store, meals, rejected)).exchange();
    }

    /** Przepis na 2 porcje, po 100 g każdego składnika. */
    private long save(String title, String... ingredients) {
        List<NewRecipeIngredient> amounts = Arrays.stream(ingredients)
                .map(name -> new NewRecipeIngredient(name, new BigDecimal(100), Unit.GRAM)).toList();
        return recipeService.saveShared(null, new NewRecipe(title, "Ugotuj.", 20, 2, Set.of(MealType.DINNER), amounts)).id();
    }
}
