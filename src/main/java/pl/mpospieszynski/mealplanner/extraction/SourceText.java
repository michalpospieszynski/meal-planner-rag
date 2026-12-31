package pl.mpospieszynski.mealplanner.extraction;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import pl.mpospieszynski.mealplanner.text.PolishWords;

/**
 * Tekst, z którego model przepisuje wartości. Sprawdza, czy naprawdę w nim są. Pomija odmianę słów, a liczby zapisane
 * słowami traktuje jak cyfry, bo model zamienia "dwie łyżki" na "2 łyżki".
 */
final class SourceText {

    /** Ile słów może dzielić ilość od nazwy składnika, np. "dwie puszki czerwonej fasoli po 400 g". */
    private static final int NEAR = 5;

    /** Ile słów można pominąć w środku cytatu, np. nazwę w "1 puszka krojonych pomidorów (400 g)". */
    private static final int MAX_GAP = 3;

    private static final List<String> UNREADABLE = PolishWords.stems(RecipeFile.UNREADABLE);

    private final List<String> stems;

    SourceText(String text) {
        this.stems = toStems(text);
    }

    boolean contains(String quote) {
        List<String> wanted = toStems(quote);
        return IntStream.range(0, stems.size()).anyMatch(start -> findEnd(wanted, start) >= 0);
    }

    /** Ilość musi stać przy nazwie, bo sama liczba, np. "2", jest zwykle w wielu miejscach tekstu. */
    boolean containsNear(String quote, String name) {
        Set<String> nameStems = Set.copyOf(toStems(name));
        if (stems.stream().noneMatch(stem -> isName(stem, nameStems))) {
            return contains(quote);
        }
        List<String> wanted = toStems(quote);
        return isNear(wanted, nameStems, false)
                // "łyżkę musztardy" model zapisuje jako "1 łyżka".
                || wanted.size() > 1 && wanted.getFirst().equals("1") && isNear(wanted.subList(1, wanted.size()), nameStems, true);
    }

    /** Czy są w nim wszystkie słowa z nazwy. Krótkich słów, np. „z”, nie liczy. */
    boolean mentions(String name) {
        Set<String> nameStems = toStems(name).stream().filter(stem -> stem.length() >= 3).collect(Collectors.toSet());
        return !nameStems.isEmpty()
                && nameStems.stream().allMatch(word -> stems.stream().anyMatch(stem -> isName(stem, Set.of(word))));
    }

    private boolean isNear(List<String> wanted, Set<String> nameStems, boolean withoutNumberBefore) {
        return IntStream.range(0, stems.size())
                .filter(start -> !withoutNumberBefore || start == 0 || !isAmount(stems.get(start - 1)))
                .anyMatch(start -> {
                    int end = findEnd(wanted, start);
                    return end >= 0 && stems.subList(Math.max(0, start - NEAR), Math.min(stems.size(), end + NEAR))
                            .stream().anyMatch(stem -> isName(stem, nameStems));
                });
    }

    /** Rdzenie „cukier” i „cukr” (cukru) różnią się, więc wystarczą trzy wspólne litery i podobna długość. */
    private static boolean isName(String stem, Set<String> nameStems) {
        return nameStems.contains(stem) || stem.length() >= 3 && nameStems.stream().anyMatch(name ->
                name.length() >= 3 && Math.abs(name.length() - stem.length()) <= 2 && name.startsWith(stem.substring(0, 3)));
    }

    /** Miejsce za ostatnim słowem cytatu albo -1. Pominąć można słowa, ale nie liczby. */
    private int findEnd(List<String> wanted, int start) {
        int position = start;
        for (int i = 0; i < wanted.size(); i++) {
            int gap = 0;
            while (position < stems.size() && !stems.get(position).equals(wanted.get(i))) {
                if (i == 0 || ++gap > MAX_GAP || isNumber(stems.get(position))) {
                    return -1;
                }
                position++;
            }
            if (position == stems.size()) {
                return -1;
            }
            position++;
        }
        return wanted.isEmpty() ? -1 : position;
    }

    /** Miejsce oznaczone jako nieczytelne mogło być liczbą, więc nie wolno przyjąć, że chodzi o jedną sztukę. */
    private static boolean isAmount(String stem) {
        return isNumber(stem) || UNREADABLE.contains(stem);
    }

    private static boolean isNumber(String word) {
        return Character.isDigit(word.charAt(0));
    }

    private static List<String> toStems(String text) {
        return PolishWords.stems(Numbers.normalize(text));
    }
}
