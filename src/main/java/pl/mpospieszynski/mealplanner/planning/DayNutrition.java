package pl.mpospieszynski.mealplanner.planning;

import java.util.List;
import java.util.Map;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Micronutrient;
import pl.mpospieszynski.mealplanner.catalog.Nutrition;

/**
 * Szacunek dla kolejnych osób, z uwzględnieniem wielkości ich porcji. Posiłków spoza planu nie obejmuje.
 * {@code people} to {@code null}, gdy wartości któregoś posiłku nie da się policzyć.
 */
record DayNutrition(int day, List<Nutrition> people, List<DayMicronutrient> micronutrients, Map<MealType, Meal> meals) {

    /**
     * {@code people} to ilości dla kolejnych osób w jednostce {@code unit}. Gdy {@code missingIngredients} nie jest puste,
     * to co najmniej tyle. {@code dailyIntake} dotyczy całego dnia, także gdy plan obejmuje tylko część posiłków.
     */
    record DayMicronutrient(
            Micronutrient name, String unit, double dailyIntake, List<Double> people, List<String> missingIngredients) {
    }

    /** {@code missingIngredients} to składniki, przez które wartości nie da się policzyć. */
    record Meal(List<Nutrition> people, List<String> missingIngredients) {
    }
}
