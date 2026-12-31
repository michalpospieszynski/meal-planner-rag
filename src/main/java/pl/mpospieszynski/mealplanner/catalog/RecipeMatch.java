package pl.mpospieszynski.mealplanner.catalog;

import java.util.Comparator;
import java.util.List;

/**
 * Znaleziony przepis. Wyższy {@code score} oznacza lepsze dopasowanie. Skala zależy od {@link SearchMode}:
 * przy wektorach to podobieństwo do 1, przy pełnotekstowym punkty {@code ts_rank}, przy hybrydowym punkty RRF,
 * a po rerankingu ocena od 0 do 3, więc nie wolno ich porównywać.
 * {@code warnings} nie jest puste, gdy przepis może zawierać wykluczony alergen.
 */
public record RecipeMatch(Recipe recipe, double score, List<AllergenWarning> warnings) {

    /** Najpierw przepisy bez ostrzeżeń, potem według punktów. */
    static final Comparator<RecipeMatch> BEST_FIRST =
            Comparator.comparing((RecipeMatch match) -> !match.warnings().isEmpty())
                    .thenComparing(Comparator.comparingDouble(RecipeMatch::score).reversed());

    RecipeMatch withScore(double score) {
        return new RecipeMatch(recipe, score, warnings);
    }
}
