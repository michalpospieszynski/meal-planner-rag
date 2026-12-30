package pl.mpospieszynski.mealplanner.catalog;

import java.util.List;
import java.util.Set;

public record Recipe(
        long id,
        String title,
        String instructions,
        int totalTimeMinutes,
        int servings,
        Set<MealType> mealTypes,
        List<RecipeIngredient> ingredients) {

    Recipe withIngredients(List<RecipeIngredient> ingredients) {
        return new Recipe(id, title, instructions, totalTimeMinutes, servings, mealTypes, ingredients);
    }
}
