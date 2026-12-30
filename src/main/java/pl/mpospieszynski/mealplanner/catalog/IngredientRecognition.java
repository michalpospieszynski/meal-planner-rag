package pl.mpospieszynski.mealplanner.catalog;

/**
 * Wynik rozpoznania składnika. Gdy {@code model} to {@code null}, zdecydował człowiek.
 * Składnik {@code suggested} jest podany razem z alergenami, bo trzeba je porównać przed połączeniem.
 */
public record IngredientRecognition(
        Ingredient ingredient, IngredientRecognizer.Verdict verdict, Ingredient suggested, String model) {
}
