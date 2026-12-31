package pl.mpospieszynski.mealplanner.catalog;

import java.util.List;

/**
 * Znaleziony przepis. Wyższy {@code score} oznacza lepsze dopasowanie. Skala zależy od {@link SearchMode}:
 * przy wektorach to podobieństwo do 1, przy pełnotekstowym punkty {@code ts_rank}, a przy hybrydowym punkty RRF, więc nie wolno ich porównywać.
 * {@code warnings} nie jest puste, gdy przepis może zawierać wykluczony alergen.
 */
public record RecipeMatch(Recipe recipe, double score, List<AllergenWarning> warnings) {

    RecipeMatch withScore(double score) {
        return new RecipeMatch(recipe, score, warnings);
    }
}
