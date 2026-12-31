package pl.mpospieszynski.mealplanner.catalog;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;

/** Tekst przepisu dla modelu: do embeddingu albo do rerankingu. */
record RecipeText(String value) {

    static RecipeText of(String title, String instructions) {
        return new RecipeText(title + "\n" + instructions);
    }

    static RecipeText withIngredients(String title, List<String> ingredients, String instructions) {
        return new RecipeText(title + "\nSkładniki: " + String.join(", ", ingredients) + "\n" + instructions);
    }

    /** Reranker dostaje też czas i posiłki, bo pytają o nie zapytania. Każdy reranker czyta ten sam tekst. */
    static RecipeText forReranking(Recipe recipe) {
        String meals = recipe.mealTypes().stream().sorted().map(RecipeText::polishName).collect(Collectors.joining(", "));
        String ingredients = recipe.ingredients().stream().map(RecipeIngredient::name).collect(Collectors.joining(", "));
        return new RecipeText("%s\nPosiłki: %s\nCzas: %d min\nSkładniki: %s\n%s".formatted(
                recipe.title(), meals, recipe.totalTimeMinutes(), ingredients, recipe.instructions()));
    }

    private static String polishName(MealType mealType) {
        return switch (mealType) {
            case BREAKFAST -> "śniadanie";
            case LUNCH -> "obiad";
            case SNACK -> "przekąska";
            case DINNER -> "kolacja";
        };
    }

    String hash() {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
