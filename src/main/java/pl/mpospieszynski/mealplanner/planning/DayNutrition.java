package pl.mpospieszynski.mealplanner.planning;

import java.util.Map;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Nutrition;
import pl.mpospieszynski.mealplanner.catalog.RecipeNutrition;

/**
 * Szacunek dla jednej osoby, która zjada po porcji każdego zaplanowanego posiłku. Posiłków spoza planu nie obejmuje.
 * {@code perPerson} to {@code null}, gdy wartości któregoś posiłku nie da się policzyć.
 */
record DayNutrition(int day, Nutrition perPerson, Map<MealType, RecipeNutrition> meals) {
}
