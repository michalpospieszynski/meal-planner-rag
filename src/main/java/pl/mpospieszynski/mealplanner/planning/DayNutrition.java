package pl.mpospieszynski.mealplanner.planning;

import java.util.List;
import java.util.Map;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Nutrition;

/**
 * Szacunek dla jednej osoby, z uwzględnieniem wielkości porcji. Posiłków spoza planu nie obejmuje.
 * {@code perPerson} to {@code null}, gdy wartości któregoś posiłku nie da się policzyć.
 */
record DayNutrition(int day, Nutrition perPerson, Map<MealType, Meal> meals) {

    /** {@code missingIngredients} to składniki, przez które wartości nie da się policzyć. */
    record Meal(Nutrition perPerson, List<String> missingIngredients) {
    }
}
