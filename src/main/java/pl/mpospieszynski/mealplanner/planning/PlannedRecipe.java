package pl.mpospieszynski.mealplanner.planning;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Nutrition;
import pl.mpospieszynski.mealplanner.catalog.Product;
import pl.mpospieszynski.mealplanner.catalog.Recipe;
import pl.mpospieszynski.mealplanner.catalog.RecipeIngredient;
import pl.mpospieszynski.mealplanner.catalog.RecipeMatch;

/**
 * Przepis z ilościami przeliczonymi na liczbę osób i części opakowań, np. 0,4 kostki fety.
 * {@code priced} to zużycie, które zmienia koszt planu: produkty nietrwałe i te z drugiego sklepu.
 * {@code index} jest wspólny dla wszystkich posiłków, a {@code ownCost} zależy od miejsca w wynikach dla posiłku
 * i oceny użytkownika. Dla lubianego dania może być ujemny.
 * {@code portions} to porcje kolejnych osób, np. 1,25 zwykłej, a {@code eaten} to wartości porcji osób z celem.
 */
record PlannedRecipe(
        int index,
        double ownCost,
        RecipeMatch match,
        List<Double> portions,
        List<Nutrition> eaten,
        List<Usage> usages,
        List<Usage> priced) {

    /** Wody z kranu się nie kupuje. */
    private static final String TAP_WATER = "woda";

    /** {@code product} to numer produktu, a {@code limited} oznacza, że obejmuje go reguła różnorodności. */
    record Usage(int product, double packages, boolean durable, boolean limited, boolean fromSecondStore) {
    }

    /** Zwraca pusty wynik, gdy brakuje produktu dla któregoś składnika albo ilości nie da się przeliczyć na opakowania. */
    static Optional<PlannedRecipe> of(
            int index,
            double ownCost,
            RecipeMatch match,
            MealType meal,
            PlanRequest request,
            Map<String, Integer> productNumbers) {
        Recipe recipe = match.recipe();
        NutritionGoal goal = request.goal();
        List<Double> portions = goal == null
                ? Collections.nCopies(request.people(), 1.0)
                : goal.portions(recipe.id(), meal);
        List<Nutrition> eaten = goal == null ? List.of() : goal.eaten(recipe.id(), portions);
        double allPortions = portions.stream().mapToDouble(Double::doubleValue).sum();
        Map<Integer, Double> packages = new LinkedHashMap<>();
        for (RecipeIngredient ingredient : recipe.ingredients()) {
            if (ingredient.name().equals(TAP_WATER)) {
                continue;
            }
            Integer number = productNumbers.get(ingredient.name());
            if (number == null) {
                return Optional.empty();
            }
            Product product = request.products().get(number);
            BigDecimal amount = product.toPackageUnit(ingredient.amount(), ingredient.unit());
            if (amount == null) {
                return Optional.empty();
            }
            double share = amount.doubleValue() * allPortions / recipe.servings()
                    / product.packageAmount().doubleValue();
            packages.merge(number, share, Double::sum);
        }
        List<Usage> usages = new ArrayList<>();
        packages.forEach((number, share) -> {
            Product product = request.products().get(number);
            usages.add(new Usage(number, share, product.durable(), !product.durable() && !product.staple(),
                    product.store() != request.mainStore()));
        });
        List<Usage> priced = usages.stream().filter(usage -> !usage.durable() || usage.fromSecondStore()).toList();
        return Optional.of(new PlannedRecipe(index, ownCost, match, portions, eaten, usages, priced));
    }
}
