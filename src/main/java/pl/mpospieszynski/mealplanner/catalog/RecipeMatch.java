package pl.mpospieszynski.mealplanner.catalog;

/**
 * Znaleziony przepis. Wyższy {@code score} oznacza lepsze dopasowanie. Skala zależy od {@link SearchMode}:
 * przy wektorach to podobieństwo do 1, przy pełnotekstowym punkty {@code ts_rank}, więc nie wolno ich porównywać.
 */
public record RecipeMatch(Recipe recipe, double score) {
}
