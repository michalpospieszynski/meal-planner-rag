package pl.mpospieszynski.mealplanner.catalog;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Zamienia zapytanie użytkownika na składnię {@code to_tsquery}. */
final class FullTextQuery {

    /**
     * Słowa bez treści. PostgreSQL nie ma polskiej listy, a bez niej "z" pasuje do prawie każdego przepisu.
     * Pominięcie "bez" i "nie" niczego nie psuje: to wyszukiwanie i tak nie rozumie negacji,
     * a wykluczeń ma pilnować filtr SQL.
     */
    private static final Set<String> STOP_WORDS = Set.of(
            "a", "aby", "albo", "ale", "ani", "bez", "być", "co", "coś", "czy", "dla", "do", "i", "jak", "jest", "lub",
            "ma", "mi", "mnie", "na", "nie", "niż", "o", "od", "oraz", "po", "pod", "przy", "się", "są", "ta", "tak",
            "te", "ten", "to", "tylko", "u", "w", "we", "z", "za", "ze", "że");

    private FullTextQuery() {
    }

    /**
     * Łączy słowa przez "lub", bo przepis rzadko zawiera wszystkie. Więcej trafień daje wyższą pozycję.
     * Zostają tylko litery i cyfry, więc żaden znak z zapytania nie zostanie operatorem.
     * Zwraca pusty tekst, gdy nie ma czego szukać.
     */
    static String of(String query) {
        return Arrays.stream(query.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(word -> !word.isEmpty() && !STOP_WORDS.contains(word))
                .collect(Collectors.joining(" | "));
    }
}
