package pl.mpospieszynski.mealplanner.interpretation;

import java.util.List;
import java.util.Set;
import pl.mpospieszynski.mealplanner.catalog.Allergen;
import pl.mpospieszynski.mealplanner.catalog.Diet;
import pl.mpospieszynski.mealplanner.catalog.FoodGroup;
import pl.mpospieszynski.mealplanner.catalog.MealType;

/**
 * Jak zrozumieliśmy prośbę i o co trzeba jeszcze zapytać użytkownika.
 * {@code usedPreferences} mówi, że {@code request} zawiera też coś z zapisanych preferencji.
 */
record Interpretation(PlanInput request, List<Question> questions, boolean usedPreferences) {

    /**
     * Ma te same pola co {@code POST /api/plans}, więc po sprawdzeniu przez użytkownika można go tam wysłać.
     * {@code null} w {@code targets} to osoba bez celu.
     */
    record PlanInput(
            String query,
            Integer days,
            Integer people,
            Set<MealType> meals,
            Integer maxTimeMinutes,
            Diet diet,
            Set<Allergen> withoutAllergens,
            Set<FoodGroup> withoutGroups,
            Set<String> withoutIngredients,
            List<Target> targets) {
    }

    /** Cel dzienny jednej osoby. */
    record Target(int energyKcal) {
    }

    record Question(Topic topic, String text) {
    }

    enum Topic {
        DAYS, PEOPLE, DIET, EXCLUSIONS, TARGETS, MEALS
    }
}
