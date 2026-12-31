package pl.mpospieszynski.mealplanner.planning;

import java.util.List;
import java.util.Map;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Nutrition;

/**
 * Szacunek dla kolejnych osób, z uwzględnieniem wielkości ich porcji. Posiłków spoza planu nie obejmuje.
 * {@code people} to {@code null}, gdy wartości któregoś posiłku nie da się policzyć.
 */
record DayNutrition(int day, List<Nutrition> people, Map<MealType, Meal> meals) {

    /** {@code missingIngredients} to składniki, przez które wartości nie da się policzyć. */
    record Meal(List<Nutrition> people, List<String> missingIngredients) {
    }
}
