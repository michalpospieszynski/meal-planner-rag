package pl.mpospieszynski.mealplanner.text;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Sprowadza odmienione słowa do wspólnego rdzenia, np. "koperek" i "koperku" do "koperk". Rdzeń służy tylko
 * do porównywania. Stemmer PostgreSQL nie łączy takich par, a pominięte wykluczenie jest groźniejsze niż gorszy wynik.
 */
public final class PolishWords {

    /** Od najdłuższych, bo obcinamy tylko jedną końcówkę. */
    private static final List<String> ENDINGS = List.of(
            "ami", "ych", "ich", "ymi", "ego", "ach", "ow", "om", "em", "ej", "a", "e", "i", "o", "u", "y");

    private static final int SHORTEST_STEM = 3;

    /** Formy słowa "mąka" bez polskich znaków. Po obcięciu końcówki byłyby rdzeniem "mak", czyli innym składnikiem. */
    private static final Set<String> FLOUR = Set.of("maka", "maki", "mace", "make");

    private PolishWords() {
    }

    /** Małe litery bez polskich znaków. */
    public static String plain(String text) {
        return Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('ł', 'l');
    }

    /** Jak {@link #plain}, podzielone na słowa i liczby. */
    public static List<String> split(String text) {
        return Arrays.stream(plain(text).split("[^\\p{L}\\p{N}]+")).filter(word -> !word.isEmpty()).toList();
    }

    public static List<String> stems(String text) {
        return split(text).stream().map(PolishWords::stem).toList();
    }

    private static String stem(String word) {
        if (FLOUR.contains(word)) {
            return "maka";
        }
        String stem = word;
        for (String ending : ENDINGS) {
            if (word.endsWith(ending) && word.length() - ending.length() >= SHORTEST_STEM) {
                stem = word.substring(0, word.length() - ending.length());
                break;
            }
        }
        // cukini-a i cukini-i, kurczaki-em i kurczak-a
        if (stem.endsWith("i") && stem.length() > SHORTEST_STEM) {
            stem = stem.substring(0, stem.length() - 1);
        }
        // koper-ek i koper-ku
        stem = stem.endsWith("ek") && stem.length() > SHORTEST_STEM ? stem.substring(0, stem.length() - 2) + "k" : stem;
        // jajk-o i jaj-a to ten sam alergen
        return stem.equals("jajk") ? "jaj" : stem;
    }
}
