package pl.mpospieszynski.mealplanner.evaluation;

import java.util.Map;
import pl.mpospieszynski.mealplanner.catalog.RecipeFilter;

/**
 * Zapytanie testowe. {@code grades}: klucz przepisu i ocena 1-3, brak wpisu oznacza 0.
 * {@code filter} to twarde warunki, które człowiek odczytał z zapytania. Bez nich pole jest pominięte.
 */
record EvaluationQuery(
        int id, String type, String split, String query, RecipeFilter filter, Map<String, Integer> grades) {

    EvaluationQuery {
        filter = filter == null ? RecipeFilter.NONE : filter;
    }

    /** Od tej oceny przepis uznajemy za pasujący. */
    static final int RELEVANT_GRADE = 2;

    /** Czy w zbiorze jest przepis, który warto znaleźć. */
    boolean hasAnswer() {
        return !grades.isEmpty();
    }

    int grade(String recipeKey) {
        return grades.getOrDefault(recipeKey, 0);
    }
}
