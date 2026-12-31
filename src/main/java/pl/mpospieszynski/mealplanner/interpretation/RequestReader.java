package pl.mpospieszynski.mealplanner.interpretation;

import java.util.List;
import pl.mpospieszynski.mealplanner.catalog.Diet;
import pl.mpospieszynski.mealplanner.catalog.MealType;

/** Model, który odczytuje prośbę zapisaną zwykłym zdaniem. Jego odpowiedź zawsze sprawdza kod. */
interface RequestReader {

    Reading read(String text);

    /**
     * Pole {@code null} albo pusta lista oznacza, że użytkownik tego nie podał.
     * {@code exclusions} to słowa użytkownika, a nie nazwy z bazy.
     */
    record Reading(
            String query,
            Integer days,
            Integer people,
            List<MealType> meals,
            Integer maxTimeMinutes,
            Diet diet,
            List<String> exclusions) {

        public Reading {
            query = query == null ? "" : query.strip();
            meals = meals == null ? List.of() : meals;
            exclusions = exclusions == null ? List.of() : exclusions;
        }
    }
}
