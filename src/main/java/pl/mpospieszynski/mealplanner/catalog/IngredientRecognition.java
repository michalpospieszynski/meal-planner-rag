package pl.mpospieszynski.mealplanner.catalog;

/**
 * Wynik rozpoznania składnika. Gdy {@code model} to {@code null}, zdecydował człowiek.
 * Gdy {@code merged} to {@code true}, składnik został automatycznie połączony ze wskazanym i już nie istnieje.
 * Składnik {@code suggested} jest podany razem z alergenami, bo trzeba je porównać przed ręcznym połączeniem.
 */
public record IngredientRecognition(
        Ingredient ingredient, IngredientRecognizer.Verdict verdict, Ingredient suggested, String model, boolean merged) {
}
