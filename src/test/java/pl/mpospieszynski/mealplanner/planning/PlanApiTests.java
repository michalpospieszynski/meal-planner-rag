package pl.mpospieszynski.mealplanner.planning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PlanApiTests {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private RecipeService recipeService;

    @Autowired
    private JdbcClient jdbcClient;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @BeforeEach
    void setUp() {
        float[] embedding = new float[1024];
        embedding[0] = 1;
        given(embeddingModel.embed(anyString())).willReturn(embedding);
        jdbcClient.sql("""
                insert into ingredient (name, allergens, possible_allergens, staple) values
                    ('feta', '{MILK}', '{}', false), ('tofu', '{SOYBEANS}', '{}', false),
                    ('ryż', '{}', '{}', false), ('chleb', '{GLUTEN}', '{MILK}', true)
                """).update();
        // W Lidlu feta pasuje do jednego przepisu bez resztek, w Biedronce nie ma tofu.
        product("feta", "LIDL", 100, false);
        product("feta", "BIEDRONKA", 400, false);
        product("tofu", "LIDL", 400, false);
        for (String store : List.of("LIDL", "BIEDRONKA")) {
            product("ryż", store, 1000, true);
            product("chleb", store, 100, false);
        }
    }

    @Test
    void choosesStoreWithSmallerLeftovers() {
        save("Ryż z fetą", EnumSet.allOf(MealType.class), "ryż", "feta");

        MvcTestResult result = plan("\"days\": 1, \"people\": 2, \"meals\": [\"DINNER\"]");

        assertThat(result).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {
                  "store": "LIDL",
                  "wastedPackages": 0.0,
                  "meals": [{"day": 1, "type": "DINNER", "recipe": {"title": "Ryż z fetą"}, "warnings": []}],
                  "shoppingList": [
                    {"product": {"ingredient": "feta"}, "packages": 1},
                    {"product": {"ingredient": "ryż"}, "packages": 1}
                  ],
                  "leftovers": [],
                  "pantry": [{"ingredient": "ryż", "amount": 900, "unit": "GRAM"}]
                }
                """);
    }

    @Test
    void plansThreeMealsByDefault() {
        save("Owsianka", Set.of(MealType.BREAKFAST), "ryż");
        save("Zupa", Set.of(MealType.LUNCH), "ryż");
        save("Kolacja", Set.of(MealType.DINNER), "ryż");

        assertThat(plan("\"days\": 1, \"people\": 2")).hasStatusOk().bodyJson()
                .extractingPath("$.meals[*].recipe.title").asArray().containsExactly("Owsianka", "Zupa", "Kolacja");
    }

    @Test
    void pantryIsUsedFirstAlsoWhenGivenByAlias() {
        jdbcClient.sql("""
                insert into ingredient_alias (name, ingredient_id) select 'ser feta', id from ingredient where name = 'feta'
                """).update();
        save("Ryż z fetą", Set.of(MealType.DINNER), "ryż", "feta");

        assertThat(plan("""
                "days": 1, "people": 2, "meals": ["DINNER"],
                "pantry": [{"ingredient": "Ser feta", "amount": 100, "unit": "GRAM"}]"""))
                .hasStatusOk().bodyJson()
                .extractingPath("$.shoppingList[*].product.ingredient").asArray().containsExactly("ryż");
        assertThat(plan("""
                "days": 1, "people": 2, "meals": ["DINNER"],
                "pantry": [{"ingredient": "fetta", "amount": 100, "unit": "GRAM"}]"""))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void excludedAllergenNeverEntersThePlan() {
        save("Ryż z fetą", Set.of(MealType.DINNER), "feta");

        assertThat(plan("\"days\": 1, \"people\": 2, \"meals\": [\"DINNER\"], \"withoutAllergens\": [\"MILK\"]"))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.detail").asString().contains("DINNER 0");
    }

    @Test
    void uncertainRecipeIsUsedOnlyWhenNecessaryAndHasWarning() {
        save("Kanapka", Set.of(MealType.DINNER), "chleb");
        save("Tofu", Set.of(MealType.DINNER), "tofu");
        String filter = "\"people\": 2, \"meals\": [\"DINNER\"], \"withoutAllergens\": [\"MILK\"]";

        assertThat(plan("\"days\": 1, " + filter)).hasStatusOk().bodyJson()
                .extractingPath("$.meals[*].recipe.title").asArray().containsExactly("Tofu");
        assertThat(plan("\"days\": 2, " + filter)).hasStatusOk().bodyJson()
                .extractingPath("$.meals[*].warnings[*].ingredient").asArray().containsExactly("chleb");
    }

    @Test
    void splitsShoppingBetweenStoresWhenNoSingleStoreIsEnough() {
        jdbcClient.sql("delete from product where store = 'LIDL' and name = 'feta'").update();
        save("Feta", Set.of(MealType.LUNCH), "feta");
        save("Tofu", Set.of(MealType.DINNER), "tofu");

        assertThat(plan("\"days\": 1, \"people\": 2, \"meals\": [\"LUNCH\", \"DINNER\"]"))
                .hasStatusOk().bodyJson().isLenientlyEqualTo("""
                        {
                          "store": "BIEDRONKA",
                          "secondStore": "LIDL",
                          "shoppingList": [
                            {"product": {"ingredient": "feta", "store": "BIEDRONKA"}},
                            {"product": {"ingredient": "tofu", "store": "LIDL"}}
                          ]
                        }
                        """);
    }

    /** Drugi sklep jest lepszy niż powtórzony składnik, a powtórzony składnik lepszy niż odmowa. */
    @Test
    void repeatsIngredientOnlyWhenSecondStoreDoesNotHelp() {
        jdbcClient.sql("delete from product where store = 'LIDL' and name = 'feta'").update();
        save("Feta", Set.of(MealType.LUNCH), "feta");
        save("Feta z ryżem", Set.of(MealType.DINNER), "feta", "ryż");
        String day = "\"days\": 1, \"people\": 2, \"meals\": [\"LUNCH\", \"DINNER\"]";

        assertThat(plan(day)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"store": "BIEDRONKA", "secondStore": null, "repeatedIngredients": ["feta"]}
                """);

        save("Tofu", Set.of(MealType.DINNER), "tofu");
        assertThat(plan(day)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"secondStore": "LIDL", "repeatedIngredients": []}
                """);
        assertThat(plan(day.replace("\"days\": 1", "\"days\": 2"))).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void ingredientOutsideCatalogueDoesNotHideRecipe() {
        jdbcClient.sql("insert into ingredient (name) values ('jarmuż')").update();
        save("Jarmuż z ryżem", Set.of(MealType.DINNER), "jarmuż", "ryż");
        String dinner = "\"days\": 1, \"people\": 2, \"meals\": [\"DINNER\"]";

        assertThat(plan(dinner)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {
                  "secondStore": null,
                  "shoppingList": [{"product": {"ingredient": "ryż"}}],
                  "buyElsewhere": [{"ingredient": "jarmuż", "amount": 100, "unit": "GRAM"}],
                  "nutrition": [{"people": null}]
                }
                """);
        // Alergeny jarmużu nie są znane, więc wykluczenie dowolnego nadal odrzuca przepis.
        assertThat(plan(dinner + ", \"withoutAllergens\": [\"MILK\"]")).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    /** Wspólne danie nie uzupełnia planu po cichu, gdy własnych jest za mało. */
    @Test
    void planOnlyFromOwnRecipesNeverUsesSharedOnes() {
        save("Wspólne", Set.of(MealType.DINNER), "feta");
        assertThat(mvc.post().uri("/api/recipes").contentType(MediaType.APPLICATION_JSON).content("""
                {"title": "Moje", "instructions": "Ugotuj.", "totalTimeMinutes": 20, "servings": 2, "mealTypes": ["DINNER"],
                 "ingredients": [{"name": "tofu", "amount": 100, "unit": "GRAM"}]}
                """)).hasStatus(HttpStatus.CREATED);
        String dinners = "\"people\": 2, \"meals\": [\"DINNER\"], \"onlyOwnRecipes\": ";

        assertThat(plan("\"days\": 1, " + dinners + true)).hasStatusOk().bodyJson()
                .extractingPath("$.meals[*].recipe.title").asArray().containsExactly("Moje");
        assertThat(plan("\"days\": 2, " + dinners + true)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(plan("\"days\": 2, " + dinners + false)).hasStatusOk();
    }

    @Test
    void singleStoreIsPreferredEvenWithMoreLeftovers() {
        // Feta z Lidla i tofu z Biedronki nie zostawiłyby resztek.
        product("tofu", "BIEDRONKA", 100, false);
        save("Feta", Set.of(MealType.LUNCH), "feta");
        save("Tofu", Set.of(MealType.DINNER), "tofu");

        assertThat(plan("\"days\": 1, \"people\": 2, \"meals\": [\"LUNCH\", \"DINNER\"]"))
                .hasStatusOk().bodyJson().extractingPath("$.secondStore").isNull();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '\'', textBlock = """
            days             | "days": 0, "people": 2
            days             | "days": 8, "people": 2
            days             | "people": 2
            people           | "days": 1, "people": 21
            meals            | "days": 1, "people": 2, "meals": []
            meals            | "days": 1, "people": 2, "meals": ["BRUNCH"]
            maxTimeMinutes   | "days": 1, "people": 2, "maxTimeMinutes": 0
            withoutAllergens | "days": 1, "people": 2, "withoutAllergens": ["MLEKO"]
            pantry[0].amount | "days": 1, "people": 2, "pantry": [{"ingredient": "feta", "amount": 0, "unit": "GRAM"}]
            unknownFields    | "days": 1, "people": 2, "withoutAllergen": ["MILK"]
            """)
    void invalidFieldIsRejectedAndNamed(String field, String body) {
        assertThat(plan(body)).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.errors").asMap().containsOnlyKeys(field);
    }

    @Test
    void shoppingListIsReturnedAsPdf() {
        MvcTestResult result = shoppingListPdf("[{\"name\": \"Lidl\", \"items\": [{\"name\": \"Feta\", \"amount\": \"1 × 200 g\"}]}]");

        assertThat(result).hasStatusOk().hasContentType(MediaType.APPLICATION_PDF);
        assertThat(result.getResponse().getContentAsByteArray()).startsWith("%PDF-".getBytes());
    }

    @Test
    void emptyShoppingListIsRejected() {
        assertThat(shoppingListPdf("[]")).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.errors").asMap().containsOnlyKeys("sections");
        assertThat(shoppingListPdf("[{\"name\": \"Lidl\", \"items\": []}]")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private MvcTestResult shoppingListPdf(String sections) {
        return mvc.post().uri("/api/plans/shopping-list/pdf").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\": \"Zakupy\", \"sections\": " + sections + "}").exchange();
    }

    private MvcTestResult plan(String fields) {
        return mvc.post().uri("/api/plans").contentType(MediaType.APPLICATION_JSON)
                .content("{\"query\": \"coś dobrego\", " + fields + "}").exchange();
    }

    private void product(String ingredient, String store, int grams, boolean durable) {
        jdbcClient.sql("""
                        insert into product (ingredient_id, store, name, package_amount, package_unit, durable, estimated)
                        select id, :store, name, :grams, 'GRAM', :durable, false from ingredient where name = :ingredient
                        """)
                .param("ingredient", ingredient).param("store", store).param("grams", grams).param("durable", durable)
                .update();
    }

    /** Przepis na 2 porcje, po 100 g każdego składnika. */
    private void save(String title, Set<MealType> meals, String... ingredients) {
        List<NewRecipeIngredient> amounts = List.of(ingredients).stream()
                .map(name -> new NewRecipeIngredient(name, new BigDecimal(100), Unit.GRAM)).toList();
        recipeService.saveShared(null, new NewRecipe(title, "Ugotuj.", 20, 2, meals, amounts));
    }
}
