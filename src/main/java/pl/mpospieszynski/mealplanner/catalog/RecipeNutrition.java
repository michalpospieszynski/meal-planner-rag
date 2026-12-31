package pl.mpospieszynski.mealplanner.catalog;

import java.util.List;

/**
 * Wartości jednej porcji, liczone z surowych składników. Gdy choć jednego nie da się policzyć, {@code perServing}
 * to {@code null}, a {@code missingIngredients} podaje które, zamiast zaniżonej sumy.
 */
public record RecipeNutrition(Nutrition perServing, List<String> missingIngredients) {

    public RecipeNutrition rounded() {
        return perServing == null ? this : new RecipeNutrition(perServing.rounded(), missingIngredients);
    }
}
