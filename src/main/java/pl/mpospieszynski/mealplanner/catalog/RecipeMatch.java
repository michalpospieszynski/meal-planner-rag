package pl.mpospieszynski.mealplanner.catalog;

/** Znaleziony przepis. Im {@code similarity} bliżej 1, tym bliższe znaczenie zapytania i przepisu. */
public record RecipeMatch(Recipe recipe, double similarity) {
}
