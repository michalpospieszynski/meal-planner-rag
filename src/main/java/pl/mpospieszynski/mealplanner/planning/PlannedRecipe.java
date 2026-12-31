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
import pl.mpospieszynski.mealplanner.catalog.Unit;

/**
 * Przepis z ilościami przeliczonymi na liczbę osób i części opakowań, np. 0,4 kostki fety.
 * {@code priced} to zużycie, które zmienia koszt planu: produkty nietrwałe i te z drugiego sklepu.
 * {@code elsewhere} to składniki spoza katalogu, które użytkownik kupuje sam.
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
        List<Usage> priced,
        List<Elsewhere> elsewhere) {

    /** Wody z kranu się nie kupuje. */
    private static final String TAP_WATER = "woda";

    /** {@code product} to numer produktu, a {@code limited} oznacza, że obejmuje go reguła różnorodności. */
    record Usage(int product, double packages, boolean durable, boolean limited, boolean fromSecondStore) {
    }

    /** Ilość na wszystkie porcje, w jednostce z przepisu. */
    record Elsewhere(String ingredient, Unit unit, double amount) {
    }

    /**
     * Zwraca pusty wynik, gdy któryś składnik ma tylko inny sklep niż dostępne w prośbie.
     * {@code elsewhereCost} podnosi koszt przepisu za każdy składnik, którego nie ma żaden sklep.
     */
    static Optional<PlannedRecipe> of(
            int index,
            double ownCost,
            double elsewhereCost,
            RecipeMatch match,
            MealType meal,
            PlanRequest request,
            Map<String, Integer> productNumbers) {
        Recipe recipe = match.recipe();
        NutritionGoal goal = request.goal();
        List<Double> portions = goal == null
                ? Collections.nCopies(request.people(), 1.0)
                : goal.portions(recipe.id(), meal);
        List<Nutrition> eaten = goal == null ? List.of() : goal.eaten(recipe.id(), meal, portions);
        double allPortions = portions.stream().mapToDouble(Double::doubleValue).sum();
        Map<Integer, Double> packages = new LinkedHashMap<>();
        List<Elsewhere> elsewhere = new ArrayList<>();
        for (RecipeIngredient ingredient : recipe.ingredients()) {
            if (ingredient.name().equals(TAP_WATER)) {
                continue;
            }
            if (!request.isInCatalogue(ingredient)) {
                elsewhere.add(new Elsewhere(ingredient.name(), ingredient.unit(),
                        ingredient.amount().doubleValue() * allPortions / recipe.servings()));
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
        return Optional.of(new PlannedRecipe(
                index, ownCost + elsewhereCost * elsewhere.size(), match, portions, eaten, usages, priced, elsewhere));
    }
}
