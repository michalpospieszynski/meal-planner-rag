package pl.mpospieszynski.mealplanner.interpretation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cele w kcal zapisane w prośbie cyframi, np. "1700kcal oraz 2500 kcal" albo "1700 i 2500 kcal". Odczytuje je kod,
 * bo liczby nie wymagają modelu. {@code perPerson} jest puste, gdy celów nie ma albo {@code unclear} każe o nie zapytać.
 */
record EnergyTargets(List<Integer> perPerson, boolean unclear) {

    static final int MIN = 1000;
    static final int MAX = 5000;

    private static final String NUMBER = "\\d{1,2}[ \u00a0]\\d{3}|\\d+";
    private static final Pattern MENTION = Pattern.compile("(?iu)kcal|kalori");

    /** Liczby przed jednostką, połączone spójnikiem lub przecinkiem. */
    private static final Pattern LISTED = Pattern.compile("(?iU)(?<!\\d)((?:" + NUMBER
            + ")(?:\\s*(?:,|/|i|oraz|a|lub)\\s*(?:" + NUMBER + "))*)\\s*(?:kcal|kilokalori|kalori)");
    private static final Pattern SINGLE = Pattern.compile(NUMBER);

    /** Liczba, która wygląda na cel, także bez jednostki, np. druga w "pierwsza 1700 kcal, druga 2500". */
    private static final Pattern LIKELY_TARGET = Pattern.compile("(?<!\\d)[1-5][ \u00a0]?\\d{3}(?!\\d)");

    /** Jedna liczba dotyczy każdej osoby. Gdy liczb jest inaczej niż osób albo są spoza zakresu, trzeba zapytać. */
    static EnergyTargets read(String text, Integer people) {
        List<Integer> found = new ArrayList<>();
        Matcher listed = LISTED.matcher(text);
        while (listed.find()) {
            Matcher single = SINGLE.matcher(listed.group(1));
            while (single.find()) {
                String digits = single.group().replaceAll("\\D", "");
                found.add(digits.length() > 4 ? Integer.MAX_VALUE : Integer.parseInt(digits));
            }
        }
        if (found.isEmpty()) {
            return new EnergyTargets(List.of(), MENTION.matcher(text).find());
        }
        boolean inRange = found.stream().allMatch(energy -> energy >= MIN && energy <= MAX);
        boolean allRead = LIKELY_TARGET.matcher(text).results().count() <= found.size();
        if (!inRange || !allRead || people == null || found.size() != 1 && found.size() != people) {
            return new EnergyTargets(List.of(), true);
        }
        return new EnergyTargets(found.size() == 1 ? Collections.nCopies(people, found.getFirst()) : found, false);
    }
}
