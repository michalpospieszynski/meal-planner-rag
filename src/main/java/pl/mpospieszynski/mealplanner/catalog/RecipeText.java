package pl.mpospieszynski.mealplanner.catalog;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/** Tekst przepisu, z którego powstaje embedding. */
record RecipeText(String value) {

    static RecipeText of(String title, String instructions) {
        return new RecipeText(title + "\n" + instructions);
    }

    static RecipeText withIngredients(String title, List<String> ingredients, String instructions) {
        return new RecipeText(title + "\nSkładniki: " + String.join(", ", ingredients) + "\n" + instructions);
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
