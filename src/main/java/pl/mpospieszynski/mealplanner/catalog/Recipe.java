package pl.mpospieszynski.mealplanner.catalog;

import java.util.Set;

public record Recipe(
        long id,
        String title,
        String instructions,
        int totalTimeMinutes,
        int servings,
        Set<MealType> mealTypes) {
}
