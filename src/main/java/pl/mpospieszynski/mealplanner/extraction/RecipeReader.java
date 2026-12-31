package pl.mpospieszynski.mealplanner.extraction;

import java.math.BigDecimal;
import java.util.List;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Unit;

/** Model, który znajduje przepis w tekście. Jego odpowiedź zawsze sprawdza kod. */
interface RecipeReader {

    Reading read(String text);

    /**
     * Czasy, porcje i ilości to słowa przepisane z tekstu, a na liczby zamienia je kod.
     * Pole {@code null} albo pusta lista oznacza, że w tekście tego nie ma.
     * Pola {@code estimated...} to szacunki modelu, używane tylko w razie braku.
     */
    record Reading(
            String title,
            List<String> times,
            String servings,
            List<MealType> mealTypes,
            List<Item> ingredients,
            String instructions,
            Integer estimatedMinutes,
            Integer estimatedServings) {

        public Reading {
            times = times == null ? List.of() : times;
            mealTypes = mealTypes == null ? List.of() : mealTypes;
            ingredients = ingredients == null ? List.of() : ingredients;
        }
    }

    record Item(String name, String quantity, BigDecimal estimatedAmount, Unit estimatedUnit) {
    }
}
