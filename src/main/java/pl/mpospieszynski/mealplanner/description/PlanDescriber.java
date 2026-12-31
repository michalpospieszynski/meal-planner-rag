package pl.mpospieszynski.mealplanner.description;

import java.util.List;

/** Model, który opisuje gotowy plan. Każde jego zdanie sprawdza kod. */
interface PlanDescriber {

    /** {@code facts} to wszystko, co model wie o planie, a {@code problems} to błędy poprzedniej próby albo pusta lista. */
    List<Sentence> describe(String facts, List<String> problems);

    /** {@code recipeIds} to przepisy, o których mówi zdanie. */
    record Sentence(String text, List<Long> recipeIds) {

        public Sentence {
            text = text == null ? "" : text.strip();
            recipeIds = recipeIds == null ? List.of() : recipeIds;
        }
    }
}
