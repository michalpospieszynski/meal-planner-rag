package pl.mpospieszynski.mealplanner.planning;

import java.math.BigDecimal;
import java.util.List;
import pl.mpospieszynski.mealplanner.catalog.AllergenWarning;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Product;
import pl.mpospieszynski.mealplanner.catalog.Recipe;

/** {@code wastedPackages} to suma niezużytych części opakowań produktów nietrwałych, np. 0,75. */
public record MealPlan(List<Meal> meals, List<Purchase> purchases, double wastedPackages) {

    long mealsWithWarnings() {
        return meals.stream().filter(meal -> !meal.warnings().isEmpty()).count();
    }

    /** Dni są liczone od 1. {@code warnings} mówią, że przepis może zawierać wykluczony alergen. */
    public record Meal(int day, MealType type, Recipe recipe, List<AllergenWarning> warnings) {
    }

    /** {@code used} i {@code leftover} są w jednostce opakowania. */
    public record Purchase(Product product, int packages, BigDecimal used, BigDecimal leftover) {
    }
}
