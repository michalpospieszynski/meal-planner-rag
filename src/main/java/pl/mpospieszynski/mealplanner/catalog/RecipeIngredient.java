package pl.mpospieszynski.mealplanner.catalog;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Set;

/**
 * Gdy {@code allergens} to {@code null}, alergeny są nieznane. Pusty zbiór oznacza ich brak.
 * {@code possibleAllergens} to alergeny zależne od producenta, {@code null} oznacza, że nikt ich nie sprawdził.
 */
public record RecipeIngredient(
        String name, BigDecimal amount, Unit unit, Set<Allergen> allergens, Set<Allergen> possibleAllergens) {

    /** Wykluczone alergeny, których nie da się wykluczyć bez etykiety. Bez sprawdzenia możliwy jest każdy z nich. */
    Set<Allergen> uncertainAmong(Set<Allergen> excluded) {
        if (possibleAllergens == null || excluded.isEmpty()) {
            return excluded;
        }
        Set<Allergen> uncertain = EnumSet.copyOf(excluded);
        uncertain.retainAll(possibleAllergens);
        return uncertain;
    }
}
