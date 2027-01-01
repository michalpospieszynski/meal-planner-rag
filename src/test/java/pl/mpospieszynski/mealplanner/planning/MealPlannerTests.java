package pl.mpospieszynski.mealplanner.planning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import pl.mpospieszynski.mealplanner.catalog.Allergen;
import pl.mpospieszynski.mealplanner.catalog.AllergenWarning;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Product;
import pl.mpospieszynski.mealplanner.catalog.Recipe;
import pl.mpospieszynski.mealplanner.catalog.RecipeIngredient;
import pl.mpospieszynski.mealplanner.catalog.RecipeMatch;
import pl.mpospieszynski.mealplanner.catalog.Store;
import pl.mpospieszynski.mealplanner.catalog.Unit;

class MealPlannerTests {

    private final MealPlanner planner = new MealPlanner(0, 2, 1, 1, 1);

    @Test
    void prefersRecipesThatUseUpWholePackages() {
        Recipe half = recipe(1, 2, grams("feta", 100));
        Recipe otherHalf = recipe(2, 2, grams("feta", 100));
        Recipe wasteful = recipe(3, 2, grams("feta", 150));

        MealPlan plan = plan(2, 2, List.of(wasteful, half, otherHalf), perishable("feta", 200));

        assertThat(ids(plan)).containsExactlyInAnyOrder(1L, 2L);
        assertThat(plan.wastedPackages()).isZero();
        assertThat(plan.meals()).extracting(MealPlan.Meal::day).containsExactly(1, 2);
    }

    @Test
    void scalesAmountsToPeopleAndBuysWholePackages() {
        MealPlan plan = plan(1, 6, List.of(recipe(1, 4, grams("feta", 200))), perishable("feta", 200));

        assertThat(plan.shoppingList().getFirst().packages()).isEqualTo(2);
        assertThat(plan.leftovers()).containsExactly(stock("feta", "100"));
        assertThat(plan.wastedPackages()).isEqualTo(0.5, within(1e-9));
    }

    @Test
    void doesNotBuyExtraPackageBecauseOfRounding() {
        List<Recipe> recipes = List.of(
                recipe(1, 3, grams("mleko", 1000)), recipe(2, 3, grams("mleko", 1000)), recipe(3, 3, grams("mleko", 1000)));

        MealPlan plan = plan(3, 1, recipes, staple("mleko", 1000));

        assertThat(plan.shoppingList().getFirst().packages()).isEqualTo(1);
        assertThat(plan.leftovers()).isEmpty();
    }

    @Test
    void convertsPiecesToGramsAndBack() {
        Product onion = new Product(Store.LIDL, "cebula", "Cebula", new BigDecimal(1000), Unit.GRAM, new BigDecimal(100), null, false, true);
        Product avocado = new Product(Store.LIDL, "awokado", "Awokado", BigDecimal.ONE, Unit.PIECE, new BigDecimal(200), null, false, false);
        Recipe recipe = recipe(1, 1,
                new RecipeIngredient("cebula", new BigDecimal(2), Unit.PIECE, null, null), grams("awokado", 100));

        MealPlan plan = plan(1, 1, List.of(recipe), onion, avocado);

        assertThat(plan.leftovers()).containsExactly(
                stock("cebula", "800"), new StockItem("awokado", new BigDecimal("0.5"), Unit.PIECE));
    }

    @Test
    void durableProductsAreBoughtButNotWasted() {
        MealPlan plan = plan(1, 2, List.of(recipe(1, 2, grams("ryż", 100))), durable("ryż", 1000));

        assertThat(plan.shoppingList()).hasSize(1);
        assertThat(plan.leftovers()).isEmpty();
        assertThat(plan.pantry()).containsExactly(stock("ryż", "900"));
        assertThat(plan.wastedPackages()).isZero();
    }

    @Test
    void sameRecipeIsNotRepeated() {
        assertThat(planner.plan(request(2, 2, List.of(recipe(1, 2, grams("ryż", 100))), durable("ryż", 1000)))).isEmpty();
    }

    @Test
    void sameProductIsUsedOncePerDayUnlessNecessary() {
        Recipe lunch = recipe(1, 2, grams("feta", 100));
        Recipe dinnerWithFeta = recipe(2, 2, grams("feta", 100));
        Recipe dinner = recipe(3, 2, grams("tofu", 50));
        List<Product> products = List.of(perishable("feta", 200), perishable("tofu", 200));

        MealPlan varied = planner.plan(new PlanRequest(1, 2,
                Map.of(MealType.LUNCH, certain(List.of(lunch)), MealType.DINNER, certain(List.of(dinnerWithFeta, dinner))),
                Store.LIDL, products, List.of(), List.of())).orElseThrow();
        assertThat(ids(varied)).containsExactly(1L, 3L);
        assertThat(varied.repeatedIngredients()).isEmpty();

        MealPlan repeated = planner.plan(new PlanRequest(1, 2,
                Map.of(MealType.LUNCH, certain(List.of(lunch)), MealType.DINNER, certain(List.of(dinnerWithFeta))),
                Store.LIDL, products, List.of(), List.of())).orElseThrow();
        assertThat(ids(repeated)).containsExactly(1L, 2L);
        assertThat(repeated.repeatedIngredients()).containsExactly("feta");
    }

    @Test
    void sameProductIsUsedTwiceForEveryStartedThreeDaysUnlessNecessary() {
        List<Recipe> four = List.of(recipe(1, 2, grams("feta", 200)), recipe(2, 2, grams("feta", 200)),
                recipe(3, 2, grams("feta", 200)), recipe(4, 2, grams("feta", 200)));

        assertThat(plan(2, 2, four, perishable("feta", 200)).repeatedIngredients()).isEmpty();
        assertThat(plan(3, 2, four, perishable("feta", 200)).repeatedIngredients()).containsExactly("feta");
        assertThat(plan(4, 2, four, perishable("feta", 200)).repeatedIngredients()).isEmpty();
    }

    /** Powtórzony składnik to ostateczność: lepsze jest nawet danie z ostrzeżeniem ocenione na minus. */
    @Test
    void repeatsProductOnlyWhenNothingElseIsLeft() {
        List<RecipeMatch> dinners = List.of(
                new RecipeMatch(recipe(1, 2, grams("feta", 200)), 0, List.of()),
                new RecipeMatch(recipe(2, 2, grams("feta", 200)), 0, List.of()),
                new RecipeMatch(recipe(3, 2, grams("feta", 200)), 0, List.of()),
                new RecipeMatch(recipe(4, 2, grams("tofu", 1)), 0, List.of(new AllergenWarning("tofu", Set.of(Allergen.MILK)))));
        List<Product> products = List.of(perishable("feta", 200), perishable("tofu", 200));
        PlanRequest request = new PlanRequest(3, 2, Map.of(MealType.DINNER, dinners), Store.LIDL,
                products, products, List.of(), List.of(), null,
                Map.of(4L, false), Set.of());

        MealPlan plan = planner.plan(request).orElseThrow();

        assertThat(ids(plan)).contains(4L);
        assertThat(plan.repeatedIngredients()).isEmpty();
    }

    /** Zakaz powtarzania dania jest ważniejszy nawet od wielu powtórzonych składników. */
    @Test
    void repeatsManyProductsRatherThanRecipe() {
        List<Recipe> recipes = new ArrayList<>(List.of(recipe(1, 2, grams("ryż", 100))));
        for (int id = 2; id <= 6; id++) {
            recipes.add(recipe(id, 2, grams("feta", 200), grams("tofu", 200), grams("por", 200)));
        }

        MealPlan plan = planner.plan(new PlanRequest(3, 2,
                Map.of(MealType.LUNCH, certain(recipes), MealType.DINNER, certain(recipes)), Store.LIDL,
                List.of(durable("ryż", 1000), perishable("feta", 200), perishable("tofu", 200), perishable("por", 200)),
                List.of(), List.of())).orElseThrow();

        assertThat(ids(plan)).containsExactlyInAnyOrder(1L, 2L, 3L, 4L, 5L, 6L);
        assertThat(plan.repeatedIngredients()).containsExactlyInAnyOrder("feta", "tofu", "por");
    }

    @Test
    void staplesAndDurablesMayRepeat() {
        List<Recipe> three = List.of(recipe(1, 2, grams("mleko", 200), grams("ryż", 100)),
                recipe(2, 2, grams("mleko", 200), grams("ryż", 100)), recipe(3, 2, grams("mleko", 200), grams("ryż", 100)));

        assertThat(planner.plan(request(3, 2, three, staple("mleko", 1000), durable("ryż", 1000)))).isPresent();
    }

    @Test
    void skipsRecipesTheStoreCannotSupply() {
        Recipe missing = recipe(1, 2, grams("tofu", 100));
        Recipe notConvertible = recipe(2, 2,
                new RecipeIngredient("feta", BigDecimal.ONE, Unit.PIECE, null, null));
        Recipe withWater = recipe(3, 2, grams("feta", 50), grams("woda", 500));

        // Druga sieć ma tofu i fetę na sztuki, więc to nie są składniki spoza katalogu.
        List<Product> catalogue = List.of(perishable("feta", 200),
                new Product(Store.BIEDRONKA, "tofu", "Tofu", new BigDecimal(200), Unit.GRAM, null, null, false, false),
                new Product(Store.BIEDRONKA, "feta", "Feta", BigDecimal.ONE, Unit.PIECE, null, null, false, false));

        MealPlan plan = planWithCatalogue(1, catalogue, List.of(), missing, notConvertible, withWater);

        assertThat(ids(plan)).containsExactly(3L);
        assertThat(plan.shoppingList()).hasSize(1);
        assertThat(plan.buyElsewhere()).isEmpty();
    }

    /** Ilości z obu dań na 2 osoby sumują się, a zapasy z domu je zmniejszają. */
    @Test
    void ingredientsNoStoreSellsAreBoughtElsewhere() {
        Recipe first = recipe(1, 1, grams("jarmuż", 100), grams("feta", 50));
        Recipe second = recipe(2, 2, grams("jarmuż", 100), new RecipeIngredient("feta", BigDecimal.ONE, Unit.PIECE, null, null));

        MealPlan plan = planWithCatalogue(2, List.of(perishable("feta", 200)),
                List.of(stock("jarmuż", "120"), stock("chałka", "300")), first, second);

        assertThat(plan.buyElsewhere()).containsExactlyInAnyOrder(
                stock("jarmuż", "180"), new StockItem("feta", BigDecimal.ONE, Unit.PIECE));
        assertThat(plan.pantry()).containsExactly(stock("chałka", "300"));
        assertThat(plan.shoppingList()).extracting(purchase -> purchase.product().ingredient()).containsExactly("feta");
    }

    @Test
    void prefersDishesTheStoreSuppliesButDoesNotHideOthers() {
        Recipe elsewhere = recipe(1, 2, grams("jarmuż", 100));
        Recipe supplied = recipe(2, 2, grams("feta", 200));
        Recipe wasteful = recipe(2, 2, grams("feta", 201));
        List<Product> catalogue = List.of(perishable("feta", 200));

        assertThat(ids(planWithCatalogue(1, catalogue, List.of(), elsewhere, supplied))).containsExactly(2L);
        assertThat(ids(new MealPlanner(0, 2, 1, 0.5, 1).plan(new PlanRequest(1, 2,
                Map.of(MealType.DINNER, certain(List.of(wasteful, elsewhere))), Store.LIDL, catalogue, List.of(), List.of()))
                .orElseThrow())).containsExactly(1L);
    }

    /** W Lidlu są tylko produkty Lidla z katalogu. */
    private MealPlan planWithCatalogue(int days, List<Product> catalogue, List<StockItem> pantry, Recipe... dinners) {
        List<Product> products = catalogue.stream().filter(product -> product.store() == Store.LIDL).toList();
        return planner.plan(new PlanRequest(days, 2, Map.of(MealType.DINNER, certain(List.of(dinners))), Store.LIDL,
                products, catalogue, pantry, List.of(), null, Map.of(), Set.of())).orElseThrow();
    }

    @Test
    void equallyGoodPlansKeepSearchOrder() {
        MealPlan plan = plan(1, 2, List.of(recipe(7, 2, grams("feta", 100)), recipe(5, 2, grams("feta", 100))),
                perishable("feta", 200));

        assertThat(ids(plan)).containsExactly(7L);
    }

    @Test
    void recipesWithWarningsAreUsedOnlyWhenNecessary() {
        List<AllergenWarning> warnings = List.of(new AllergenWarning("chleb", Set.of(Allergen.MILK)));
        RecipeMatch uncertain = new RecipeMatch(recipe(1, 2, grams("chleb", 500)), 1, warnings);
        RecipeMatch wasteful = new RecipeMatch(recipe(2, 2, grams("feta", 20)), 0, List.of());
        List<Product> products = List.of(staple("chleb", 500), perishable("feta", 200));
        Map<MealType, List<RecipeMatch>> dinners = Map.of(MealType.DINNER, List.of(uncertain, wasteful));

        MealPlan oneDay = planner.plan(new PlanRequest(1, 2, dinners, Store.LIDL, products, List.of(), List.of())).orElseThrow();
        MealPlan twoDays = planner.plan(new PlanRequest(2, 2, dinners, Store.LIDL, products, List.of(), List.of())).orElseThrow();

        assertThat(ids(oneDay)).containsExactly(2L);
        assertThat(ids(twoDays)).containsExactlyInAnyOrder(1L, 2L);
        assertThat(twoDays.meals()).filteredOn(meal -> meal.recipe().id() == 1)
                .extracting(MealPlan.Meal::warnings).containsExactly(warnings);
    }

    @Test
    void positionCostTradesLeftoversForBetterMatch() {
        Recipe best = recipe(1, 2, grams("feta", 150));
        Recipe second = recipe(2, 2, grams("feta", 200));
        PlanRequest request = request(1, 2, List.of(best, second), perishable("feta", 200));

        MealPlan cheap = new MealPlanner(0.2, 2, 1, 1, 1).plan(request).orElseThrow();
        MealPlan matching = new MealPlanner(0.3, 2, 1, 1, 1).plan(request).orElseThrow();

        assertThat(ids(cheap)).containsExactly(2L);
        assertThat(cheap.cost()).isEqualTo(0.2, within(1e-9));
        assertThat(ids(matching)).containsExactly(1L);
        assertThat(matching.wastedPackages()).isEqualTo(0.25, within(1e-9));
    }

    /** Ten sam przepis może być pierwszy dla obiadu, a ostatni dla kolacji. */
    @Test
    void positionIsCountedSeparatelyForEachMeal() {
        Recipe first = recipe(1, 2, grams("ryż", 100));
        Recipe second = recipe(2, 2, grams("ryż", 100));

        MealPlan plan = new MealPlanner(0.1, 2, 1, 1, 1).plan(new PlanRequest(1, 2,
                Map.of(MealType.LUNCH, certain(List.of(second, first)), MealType.DINNER, certain(List.of(first, second))),
                Store.LIDL, List.of(durable("ryż", 1000)), List.of(), List.of())).orElseThrow();

        assertThat(ids(plan)).containsExactly(2L, 1L);
    }

    @Test
    void productsFromSecondStoreAreBoughtOnlyWhenNecessary() {
        Product tofu = new Product(Store.BIEDRONKA, "tofu", "Tofu", new BigDecimal(100), Unit.GRAM, null, null, false, false);
        Product rice = new Product(Store.BIEDRONKA, "ryż", "Ryż", new BigDecimal(1000), Unit.GRAM, null, null, true, false);
        Recipe perfectTofu = recipe(1, 2, grams("tofu", 100));
        Recipe perfectRice = recipe(2, 2, grams("ryż", 100));
        Recipe wasteful = recipe(3, 2, grams("feta", 20));
        List<Recipe> dinners = List.of(perfectTofu, perfectRice, wasteful);

        MealPlan oneDay = plan(1, 2, dinners, perishable("feta", 200), tofu, rice);
        MealPlan threeDays = plan(3, 2, dinners, perishable("feta", 200), tofu, rice);

        assertThat(ids(oneDay)).containsExactly(3L);
        assertThat(ids(threeDays)).containsExactlyInAnyOrder(1L, 2L, 3L);
        assertThat(threeDays.cost()).isEqualTo(2 * PlanDraft.SECOND_STORE + threeDays.wastedPackages(), within(1e-6));
    }

    /** Drugi zakup w drugim sklepie kosztuje więcej niż ponowne użycie tego samego produktu. */
    @Test
    void reusesProductsAlreadyBoughtInSecondStore() {
        Product rice = new Product(Store.BIEDRONKA, "ryż", "Ryż", new BigDecimal(1000), Unit.GRAM, null, null, true, false);
        Product groats = new Product(Store.BIEDRONKA, "kasza", "Kasza", new BigDecimal(1000), Unit.GRAM, null, null, true, false);

        MealPlan plan = plan(2, 2, List.of(recipe(1, 2, grams("ryż", 100)), recipe(2, 2, grams("kasza", 100)),
                recipe(3, 2, grams("ryż", 100))), rice, groats);

        assertThat(plan.shoppingList()).extracting(purchase -> purchase.product().ingredient()).containsExactly("ryż");
    }

    @Test
    void usesPantryBeforeShopping() {
        List<StockItem> pantry = List.of(stock("feta", "150"), stock("ryż", "50"));

        MealPlan plan = planWithPantry(pantry, recipe(1, 2, grams("feta", 200), grams("ryż", 100)));

        assertThat(plan.shoppingList()).extracting(MealPlan.Purchase::packages).containsExactly(1, 1);
        assertThat(plan.leftovers()).containsExactly(stock("feta", "150"));
        assertThat(plan.pantry()).containsExactly(stock("ryż", "950"));
    }

    @Test
    void doesNotBuyWhatIsAtHome() {
        MealPlan plan = planWithPantry(List.of(stock("feta", "50"), stock("feta", "150")), recipe(1, 2, grams("feta", 200)));

        assertThat(plan.shoppingList()).isEmpty();
        assertThat(plan.leftovers()).isEmpty();
        assertThat(plan.wastedPackages()).isZero();
    }

    @Test
    void prefersRecipesThatUseUpPerishablePantry() {
        Recipe withFeta = recipe(1, 2, grams("feta", 100));
        Recipe withTofu = recipe(2, 2, grams("tofu", 200));

        MealPlan plan = planWithPantry(List.of(stock("feta", "100")), withTofu, withFeta);

        assertThat(ids(plan)).containsExactly(1L);
        assertThat(plan.cost()).isEqualTo(0, within(1e-6));
    }

    @Test
    void unusedPantryIsReturned() {
        List<StockItem> pantry = List.of(stock("feta", "100"), stock("ryż", "200"), stock("chałka", "300"));

        MealPlan plan = planWithPantry(pantry, recipe(1, 2, grams("tofu", 200)));

        assertThat(plan.leftovers()).containsExactly(stock("feta", "100"));
        assertThat(plan.pantry()).containsExactlyInAnyOrder(stock("ryż", "200"), stock("chałka", "300"));
        assertThat(plan.wastedPackages()).isEqualTo(0.5, within(1e-9));
    }

    @Test
    void productAtHomeDoesNotCountAsBoughtInSecondStore() {
        Product tofu = new Product(Store.BIEDRONKA, "tofu", "Tofu", new BigDecimal(200), Unit.GRAM, null, null, false, false);
        PlanRequest request = new PlanRequest(1, 2,
                Map.of(MealType.DINNER, certain(List.of(recipe(1, 2, grams("tofu", 200))))),
                Store.LIDL, List.of(tofu), List.of(stock("tofu", "200")), List.of());

        assertThat(planner.plan(request).orElseThrow().cost()).isEqualTo(0, within(1e-6));
    }

    /** Sklep ma fetę i tofu po 200 g oraz ryż po 1000 g. */
    private MealPlan planWithPantry(List<StockItem> pantry, Recipe... dinners) {
        return planner.plan(new PlanRequest(1, 2, Map.of(MealType.DINNER, certain(List.of(dinners))), Store.LIDL,
                List.of(perishable("feta", 200), perishable("tofu", 200), durable("ryż", 1000)), pantry, List.of())).orElseThrow();
    }

    private static StockItem stock(String ingredient, String grams) {
        return new StockItem(ingredient, new BigDecimal(grams), Unit.GRAM);
    }

    /** Oba dania zostawiają tyle samo resztek, więc rozstrzyga ocena, a bez niej miejsce w wynikach. */
    @Test
    void ratingsDecideBetweenSimilarDishes() {
        List<Recipe> dinners = List.of(recipe(1, 2, grams("feta", 100)), recipe(2, 2, grams("feta", 100)));

        assertThat(ids(ratedPlan(1, dinners, Map.of()))).containsExactly(1L);
        assertThat(ids(ratedPlan(1, dinners, Map.of(2L, true)))).containsExactly(2L);
        assertThat(ids(ratedPlan(1, dinners, Map.of(1L, false)))).containsExactly(2L);
    }

    @Test
    void dislikedDishIsUsedOnlyWhenNecessary() {
        List<Recipe> dinners = List.of(recipe(1, 2, grams("feta", 200)), recipe(2, 2, grams("jajko", 10)));

        assertThat(ids(ratedPlan(1, dinners, Map.of(1L, false)))).containsExactly(2L);
        assertThat(ids(ratedPlan(2, dinners, Map.of(1L, false)))).containsExactlyInAnyOrder(1L, 2L);
    }

    /** Premia obniża koszt planu, ale nie może przepuścić powtórzonego dania. */
    @Test
    void bonusDoesNotAllowRepeatedDish() {
        List<Recipe> dinners = List.of(recipe(1, 2, grams("feta", 100)));

        assertThat(findRatedPlan(2, dinners, Map.of(1L, true), Set.of())).isEmpty();
        assertThat(findRatedPlan(2, dinners, Map.of(), Set.of(1L))).isEmpty();
    }

    /** Własne danie wygrywa z równie dobrym wspólnym, ale nie z ocenionym na plus i minus nie przestaje działać. */
    @Test
    void ownDishIsPreferredLikeLikedOne() {
        List<Recipe> dinners = List.of(recipe(1, 2, grams("feta", 100)), recipe(2, 2, grams("feta", 100)));

        assertThat(ids(ratedPlan(1, dinners, Map.of(), Set.of(2L)))).containsExactly(2L);
        assertThat(ids(ratedPlan(1, dinners, Map.of(1L, true), Set.of(2L)))).containsExactly(1L);
        assertThat(ids(ratedPlan(1, dinners, Map.of(2L, false), Set.of(2L)))).containsExactly(1L);
    }

    private static MealPlan ratedPlan(int days, List<Recipe> dinners, Map<Long, Boolean> ratings) {
        return ratedPlan(days, dinners, ratings, Set.of());
    }

    private static MealPlan ratedPlan(
            int days, List<Recipe> dinners, Map<Long, Boolean> ratings, Set<Long> ownRecipes) {
        return findRatedPlan(days, dinners, ratings, ownRecipes).orElseThrow();
    }

    private static Optional<MealPlan> findRatedPlan(
            int days, List<Recipe> dinners, Map<Long, Boolean> ratings, Set<Long> ownRecipes) {
        return new MealPlanner(0.2, 2, 1, 1, 1).plan(new PlanRequest(days, 2, Map.of(MealType.DINNER, certain(dinners)),
                Store.LIDL, List.of(perishable("feta", 200), perishable("jajko", 200)), List.of(), List.of(), List.of(), null,
                ratings, ownRecipes));
    }

    @Test
    void rejectsInvalidRequests() {
        assertThatIllegalArgumentException().isThrownBy(() -> request(0, 2, List.of(), durable("ryż", 1000)));
        assertThatIllegalArgumentException().isThrownBy(() -> planner.plan(
                request(1, 2, List.of(), durable("ryż", 1000), durable("ryż", 500))));
    }

    private MealPlan plan(int days, int people, List<Recipe> dinners, Product... products) {
        return planner.plan(request(days, people, dinners, products)).orElseThrow();
    }

    private static PlanRequest request(int days, int people, List<Recipe> dinners, Product... products) {
        return new PlanRequest(days, people, Map.of(MealType.DINNER, certain(dinners)), Store.LIDL, Arrays.asList(products), List.of(), List.of());
    }

    private static List<RecipeMatch> certain(List<Recipe> recipes) {
        return recipes.stream().map(recipe -> new RecipeMatch(recipe, 0, List.of())).toList();
    }

    private static List<Long> ids(MealPlan plan) {
        return plan.meals().stream().map(meal -> meal.recipe().id()).toList();
    }

    private static Recipe recipe(long id, int servings, RecipeIngredient... ingredients) {
        Set<MealType> anyMeal = EnumSet.allOf(MealType.class);
        return new Recipe(id, "Przepis " + id, "Ugotuj.", 30, servings, anyMeal, List.of(ingredients));
    }

    private static RecipeIngredient grams(String name, int amount) {
        return new RecipeIngredient(name, new BigDecimal(amount), Unit.GRAM, null, null);
    }

    private static Product perishable(String ingredient, int grams) {
        return new Product(Store.LIDL, ingredient, ingredient, new BigDecimal(grams), Unit.GRAM, null, null, false, false);
    }

    private static Product staple(String ingredient, int grams) {
        return new Product(Store.LIDL, ingredient, ingredient, new BigDecimal(grams), Unit.GRAM, null, null, false, true);
    }

    private static Product durable(String ingredient, int grams) {
        return new Product(Store.LIDL, ingredient, ingredient, new BigDecimal(grams), Unit.GRAM, null, null, true, false);
    }
}
