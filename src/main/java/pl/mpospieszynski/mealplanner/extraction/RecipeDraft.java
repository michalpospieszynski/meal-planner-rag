package pl.mpospieszynski.mealplanner.extraction;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Unit;

/** Przepis odczytany z tekstu, do sprawdzenia przez użytkownika. Pole {@code null} oznacza brak, o który pytamy. */
record RecipeDraft(
        String title,
        String instructions,
        Integer totalTimeMinutes,
        Integer servings,
        Set<MealType> mealTypes,
        List<Ingredient> ingredients,
        List<Question> questions) {

    /** {@code text} to ilość słowami z przepisu, a {@code estimated} oznacza przeliczoną miarę domową. */
    record Ingredient(String name, BigDecimal amount, Unit unit, String text, boolean estimated) {
    }

    record Question(Topic topic, String text) {
    }

    enum Topic {
        TITLE, TIME, SERVINGS, MEALS, INGREDIENTS, INSTRUCTIONS
    }
}
