package pl.mpospieszynski.mealplanner.extraction;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Unit;

/**
 * Przepis odczytany z tekstu, do sprawdzenia przez użytkownika. Pole {@code null} oznacza brak, o który pytamy.
 * {@code estimated} to pola, których nie było w tekście, więc oszacował je model.
 */
record RecipeDraft(
        String title,
        String instructions,
        Integer totalTimeMinutes,
        Integer servings,
        Set<MealType> mealTypes,
        List<Ingredient> ingredients,
        Set<Topic> estimated,
        List<Question> questions) {

    /**
     * {@code text} to ilość słowami z przepisu, a {@code estimated} oznacza przeliczoną miarę domową lub środek zakresu,
     * a {@code estimatedByModel} szacunek modelu, np. dla „1 słoik” albo „do smaku”.
     */
    record Ingredient(String name, BigDecimal amount, Unit unit, String text, boolean estimated, boolean estimatedByModel) {
    }

    record Question(Topic topic, String text) {
    }

    /** {@code SOURCE} dotyczy całego przepisu, a nie jednego pola, a {@code AMOUNT} brakującej ilości. */
    enum Topic {
        SOURCE, TITLE, TIME, SERVINGS, MEALS, INGREDIENTS, AMOUNT, INSTRUCTIONS
    }
}
