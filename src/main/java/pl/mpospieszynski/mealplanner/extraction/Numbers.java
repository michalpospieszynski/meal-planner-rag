package pl.mpospieszynski.mealplanner.extraction;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import pl.mpospieszynski.mealplanner.text.PolishWords;

/** Liczby zapisane tak, jak w przepisach: "1,5", "1 i 1/2", "½", "dwie", "pół". */
final class Numbers {

    /** Liczba po {@link #normalize}. */
    static final String NUMBER = "\\d+(?: i)? \\d+/\\d+|\\d+/\\d+|\\d+(?:[.,]\\d+)?";

    private static final Map<String, String> WORDS = Map.ofEntries(
            Map.entry("jeden", "1"), Map.entry("jedna", "1"), Map.entry("jedno", "1"), Map.entry("jednej", "1"),
            Map.entry("dwa", "2"), Map.entry("dwie", "2"), Map.entry("dwoch", "2"), Map.entry("dwojga", "2"),
            Map.entry("trzy", "3"), Map.entry("trzech", "3"), Map.entry("cztery", "4"), Map.entry("czterech", "4"),
            Map.entry("piec", "5"), Map.entry("pieciu", "5"), Map.entry("szesc", "6"), Map.entry("szesciu", "6"),
            Map.entry("osiem", "8"), Map.entry("osmiu", "8"), Map.entry("dziesiec", "10"), Map.entry("dziesieciu", "10"),
            Map.entry("dwanascie", "12"), Map.entry("dwunastu", "12"),
            Map.entry("pol", "1/2"), Map.entry("cwierc", "1/4"), Map.entry("poltora", "1 1/2"), Map.entry("poltorej", "1 1/2"));

    private static final Pattern WORD = Pattern.compile("\\p{L}+");
    private static final Pattern RANGE = Pattern.compile("\\d\\s*(?:-|–|—|do|lub|albo)\\s*\\d");

    private static final Pattern FULL_RANGE = Pattern.compile(
            "(" + NUMBER + ")\\s*(?:-|–|—|do|lub|albo)\\s*(" + NUMBER + ")");

    private Numbers() {
    }

    /** Małe litery bez polskich znaków, a liczby zapisane słowami lub znakiem ułamka zamienione na cyfry. */
    static String normalize(String text) {
        String fractions = text.replace("½", " 1/2").replace("¼", " 1/4").replace("¾", " 3/4");
        return WORD.matcher(PolishWords.plain(fractions))
                .replaceAll(word -> WORDS.getOrDefault(word.group(), word.group()))
                .replaceAll("\\s+", " ")
                .strip();
    }

    /** "2-3" nie jest jedną liczbą, więc o wybór trzeba zapytać. */
    static boolean hasRange(String normalized) {
        return RANGE.matcher(normalized).find();
    }

    /**
     * Zamienia "4-6" na "5". Szerokiego zakresu nie zamienia, bo "1 albo 200 g" to dwie różne miary,
     * a środek nie byłby dobrym przybliżeniem.
     */
    static String averageRanges(String normalized) {
        return FULL_RANGE.matcher(normalized).replaceAll(range -> {
            BigDecimal from = parse(range.group(1));
            BigDecimal to = parse(range.group(2));
            return from.compareTo(to) < 0 && to.compareTo(from.multiply(BigDecimal.valueOf(3))) <= 0
                    ? from.add(to).divide(BigDecimal.TWO, MathContext.DECIMAL64).stripTrailingZeros().toPlainString()
                    : range.group();
        });
    }

    static BigDecimal parse(String number) {
        BigDecimal sum = BigDecimal.ZERO;
        for (String part : number.replace(" i ", " ").split(" ")) {
            String[] fraction = part.split("/");
            BigDecimal value = new BigDecimal(fraction[0].replace(',', '.'));
            if (fraction.length == 2) {
                BigDecimal divisor = new BigDecimal(fraction[1]);
                value = divisor.signum() == 0 ? BigDecimal.ZERO : value.divide(divisor, MathContext.DECIMAL64);
            }
            sum = sum.add(value);
        }
        return sum;
    }

    /** Liczba porcji, np. z "dla 4 osób". {@code null}, gdy nie ma jednej całkowitej liczby. */
    static Integer readServings(String text) {
        String normalized = normalize(text);
        Matcher matcher = Pattern.compile(NUMBER).matcher(normalized);
        if (hasRange(normalized) || !matcher.find()) {
            return null;
        }
        String number = matcher.group();
        return matcher.find() || !number.matches("[1-9]\\d?") ? null : Integer.valueOf(number);
    }

    private static final Pattern TIME = Pattern.compile("(" + NUMBER + ")? ?(godz\\w*|h|min\\w*)\\b");

    /** Minuty, np. z "1 godz. 10 min" albo "półtorej godziny". {@code null}, gdy czas jest niejasny. */
    static Integer readMinutes(String text) {
        String normalized = normalize(text);
        if (hasRange(normalized)) {
            return null;
        }
        BigDecimal minutes = BigDecimal.ZERO;
        Matcher matcher = TIME.matcher(normalized);
        while (matcher.find()) {
            BigDecimal value = matcher.group(1) == null ? BigDecimal.ONE : parse(matcher.group(1));
            minutes = minutes.add(matcher.group(2).startsWith("min") ? value : value.multiply(BigDecimal.valueOf(60)));
        }
        int result = minutes.intValue();
        return result > 0 && result <= 7 * 24 * 60 ? result : null;
    }
}
