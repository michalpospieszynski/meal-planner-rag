package pl.mpospieszynski.mealplanner.catalog;

/** Wektor razem z modelem i skrótem tekstu, z którego powstał. */
record RecipeEmbedding(String model, String textHash, float[] vector) {
}
