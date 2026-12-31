package pl.mpospieszynski.mealplanner.rating;

/** {@code liked} to plus, a {@code false} to minus. Danie bez oceny nie ma wpisu. */
record Rating(long recipeId, String title, boolean liked) {
}
