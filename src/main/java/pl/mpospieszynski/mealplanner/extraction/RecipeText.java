package pl.mpospieszynski.mealplanner.extraction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import pl.mpospieszynski.mealplanner.text.PolishWords;

/** Tekst przepisu ze strony lub pliku. {@code cut} oznacza, że koniec nie zmieścił się w limicie. */
record RecipeText(String value, boolean cut) {

    /** Nagłówek odnośników pod przepisem, np. „Zobacz również”. Ich składniki wyglądałyby na pominięte przez model. */
    private static final Pattern OTHER_RECIPES = Pattern.compile(
            "(?:zobacz|sprawdz|przeczytaj|sprobuj) (?:tez|takze|rowniez)\\W*|(?:podobne|powiazane|polecane|inne) (?:przepisy|wpisy)\\W*");

    /** Tyle linii przed składnikami zostaje, gdy tekst jest za długi. Bywają tam czas, porcje, a nawet same składniki. */
    private static final int LINES_BEFORE = 12;

    /** Tyle linii po słowie „składniki” sprawdzamy, czy są w nich ilości. */
    private static final int LINES_CHECKED = 12;

    static RecipeText of(String text, int maxLength) {
        return text.length() <= maxLength ? new RecipeText(text, false) : new RecipeText(text.substring(0, maxLength), true);
    }

    /** Pierwsza linia to tytuł. Z długiego tekstu pomija wstęp przed składnikami. */
    static RecipeText of(List<String> lines, int maxLength) {
        List<String> recipe = new ArrayList<>(lines);
        int ingredients = findIngredients(recipe);
        IntStream.range(ingredients, recipe.size()).filter(i -> OTHER_RECIPES.matcher(PolishWords.plain(recipe.get(i))).matches())
                .findFirst()
                .ifPresent(end -> recipe.subList(end, recipe.size()).clear());
        String text = String.join("\n", recipe);
        int start = ingredients - LINES_BEFORE;
        if (text.length() <= maxLength || start <= 1) {
            return of(text, maxLength);
        }
        return of(recipe.getFirst() + "\n" + String.join("\n", recipe.subList(start, recipe.size())), maxLength);
    }

    /** Linia o składnikach, po której jest najwięcej ilości. Samo słowo „składniki” bywa też w menu i we wstępie. */
    private static int findIngredients(List<String> lines) {
        return IntStream.range(0, lines.size())
                .filter(i -> PolishWords.plain(lines.get(i)).contains("skladnik"))
                .boxed()
                .max(Comparator.comparingLong((Integer i) -> countAmounts(lines, i)).thenComparing(Comparator.reverseOrder()))
                .orElse(0);
    }

    private static long countAmounts(List<String> lines, int start) {
        return lines.subList(start, Math.min(lines.size(), start + LINES_CHECKED)).stream()
                .filter(line -> line.length() < 80 && line.chars().anyMatch(Character::isDigit))
                .count();
    }
}
