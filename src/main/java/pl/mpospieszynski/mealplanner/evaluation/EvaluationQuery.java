package pl.mpospieszynski.mealplanner.evaluation;

import java.util.Map;

/** Zapytanie testowe. {@code grades}: klucz przepisu i ocena 1-3, brak wpisu oznacza 0. */
record EvaluationQuery(int id, String type, String split, String query, Map<String, Integer> grades) {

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
