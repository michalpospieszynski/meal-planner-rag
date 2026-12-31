package pl.mpospieszynski.mealplanner.planning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Nutrition;
import pl.mpospieszynski.mealplanner.catalog.Product;
import pl.mpospieszynski.mealplanner.catalog.Recipe;
import pl.mpospieszynski.mealplanner.catalog.RecipeIngredient;
import pl.mpospieszynski.mealplanner.catalog.RecipeMatch;
import pl.mpospieszynski.mealplanner.catalog.RecipeNutrition;
import pl.mpospieszynski.mealplanner.catalog.Store;
import pl.mpospieszynski.mealplanner.catalog.Unit;

class NutritionGoalTests {

    private static final Set<MealType> WHOLE_DAY = EnumSet.allOf(MealType.class);
    private static final NutritionTarget TARGET = new NutritionTarget(2000, 100, 20);

    @Test
    void omittedProteinAndFibreGetReferenceValues() {
        assertThat(new NutritionTarget(2400, null, null)).isEqualTo(new NutritionTarget(2400, 60, 25));
    }

    /** Obiad ma 800 z 2000 kcal, śniadanie 500, a kolacja 700. */
    @ParameterizedTest
    @CsvSource({"800, LUNCH, 1", "640, LUNCH, 1.25", "630, LUNCH, 1.25", "200, LUNCH, 1.5", "2000, LUNCH, 0.75",
            "500, BREAKFAST, 1", "500, DINNER, 1.4", "0, DINNER, 1"})
    void portionFollowsEnergyOfMealWithinLimits(double energy, MealType meal, double portion) {
        assertThat(goal(Map.of(1L, nutrition(energy, 0, 0))).portion(1, meal)).isEqualTo(portion);
    }

    @Test
    void unknownNutritionKeepsPortionAndCountsAsNothing() {
        NutritionGoal goal = goal(Map.of(1L, new RecipeNutrition(null, List.of("feta"))));

        assertThat(goal.portion(1, MealType.LUNCH)).isEqualTo(1);
        assertThat(goal.perServing(1)).isEqualTo(Nutrition.ZERO);
        assertThat(goal.perServing(2)).isEqualTo(Nutrition.ZERO);
    }

    @Test
    void deviationCountsEnergyBothWaysButOnlyShortageOfProteinAndFibre() {
        NutritionGoal goal = goal(Map.of());

        assertThat(goal.forMeals(WHOLE_DAY).deviation(2000, 150, 40)).isCloseTo(0, within(1e-9));
        assertThat(goal.forMeals(WHOLE_DAY).deviation(2200, 100, 20)).isCloseTo(0.1, within(1e-9));
        assertThat(goal.forMeals(WHOLE_DAY).deviation(1800, 50, 15)).isCloseTo(0.1 + 0.5 + 0.25, within(1e-9));
        assertThat(goal.forMeals(Set.of(MealType.DINNER)).deviation(700, 35, 7)).isCloseTo(0, within(1e-9));
    }

    /** Pierwszy przepis lepiej pasuje do zapytania, a drugi ma dość białka. Resztki są takie same. */
    @Test
    void targetOutweighsSmallDifferenceInMatchOnlyWhenGiven() {
        List<RecipeMatch> dinners = List.of(match(1, "ryż"), match(2, "ryż"));
        NutritionGoal goal = goal(Map.of(1L, nutrition(700, 5, 7), 2L, nutrition(700, 35, 7)));

        assertThat(planned(dinners, goal, 2)).isEqualTo(2);
        assertThat(planned(dinners, goal, 0)).isEqualTo(1);
        assertThat(planned(dinners, null, 2)).isEqualTo(1);
    }

    @Test
    void shoppingIncludesPortionSize() {
        NutritionGoal goal = goal(Map.of(1L, nutrition(500, 35, 7)));

        MealPlan plan = plan(List.of(match(1, "feta")), goal, 2);

        // Zwykła porcja to 100 g na osobę, a ta jest 1,4 raza większa: 280 g z dwóch opakowań po 200 g.
        assertThat(plan.meals()).extracting(MealPlan.Meal::portion).containsExactly(1.4);
        assertThat(plan.shoppingList()).extracting(MealPlan.Purchase::packages).containsExactly(2);
        assertThat(plan.leftovers()).extracting(StockItem::amount).containsExactly(new BigDecimal("120"));
    }

    private static long planned(List<RecipeMatch> dinners, NutritionGoal goal, double nutritionCost) {
        return plan(dinners, goal, nutritionCost).meals().getFirst().recipe().id();
    }

    private static MealPlan plan(List<RecipeMatch> dinners, NutritionGoal goal, double nutritionCost) {
        List<Product> products = List.of(product("ryż", true), product("feta", false));
        return new MealPlanner(0.2, nutritionCost).plan(new PlanRequest(1, 2, Map.of(MealType.DINNER, dinners),
                Store.LIDL, products, List.of(), List.of(), goal)).orElseThrow();
    }

    /** Przepis na 2 porcje, po 100 g składnika na porcję. */
    private static RecipeMatch match(long id, String ingredient) {
        return new RecipeMatch(new Recipe(id, "Przepis " + id, "Ugotuj.", 30, 2, WHOLE_DAY,
                List.of(new RecipeIngredient(ingredient, new BigDecimal(200), Unit.GRAM, null, null))), 0, List.of());
    }

    private static Product product(String ingredient, boolean durable) {
        return new Product(Store.LIDL, ingredient, ingredient, new BigDecimal(200), Unit.GRAM, null, durable, false);
    }

    private static NutritionGoal goal(Map<Long, RecipeNutrition> recipes) {
        return new NutritionGoal(TARGET, recipes);
    }

    private static RecipeNutrition nutrition(double energy, double protein, double fibre) {
        return new RecipeNutrition(eaten(energy, protein, fibre), List.of());
    }

    private static Nutrition eaten(double energy, double protein, double fibre) {
        return new Nutrition(energy, protein, 0, 0, fibre);
    }
}
