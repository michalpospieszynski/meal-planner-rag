package pl.mpospieszynski.mealplanner.extraction;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import pl.mpospieszynski.mealplanner.catalog.Unit;
import pl.mpospieszynski.mealplanner.text.PolishWords;

/**
 * Ilość z przepisu w jednostkach bazy. {@code estimated} oznacza przeliczoną miarę domową, np. łyżkę na mililitry,
 * albo środek zakresu, np. 5 sztuk z "4-6".
 * Miary, której nie da się przeliczyć, np. garści albo puszki bez wagi, kod nie zgaduje. Szacuje ją model.
 */
record Quantity(BigDecimal amount, Unit unit, boolean estimated) {

    /** Więcej w przepisie domowym to raczej pomyłka modelu. */
    private static final BigDecimal MAX_GRAMS = BigDecimal.valueOf(5000);
    private static final BigDecimal MAX_PIECES = BigDecimal.valueOf(50);

    private record Measure(BigDecimal amount, Unit unit) {

        static Measure of(int amount, Unit unit) {
            return new Measure(BigDecimal.valueOf(amount), unit);
        }
    }

    private static final Map<String, Measure> METRIC = Map.of(
            "kg", Measure.of(1000, Unit.GRAM), "dag", Measure.of(10, Unit.GRAM), "dkg", Measure.of(10, Unit.GRAM),
            "g", Measure.of(1, Unit.GRAM), "ml", Measure.of(1, Unit.MILLILITRE), "l", Measure.of(1000, Unit.MILLILITRE));

    /** Początki słów, bo miary są odmienione. Łyżeczka jest przed łyżką. Ząbek dotyczy czosnku. */
    private static final Map<String, Measure> HOUSEHOLD = new LinkedHashMap<>();

    static {
        HOUSEHOLD.put("lyzecz", Measure.of(5, Unit.MILLILITRE));
        HOUSEHOLD.put("lyz", Measure.of(15, Unit.MILLILITRE));
        HOUSEHOLD.put("szklan", Measure.of(250, Unit.MILLILITRE));
        HOUSEHOLD.put("szczypt", Measure.of(1, Unit.GRAM));
        HOUSEHOLD.put("zab", Measure.of(4, Unit.GRAM));
    }

    private static final Pattern METRIC_AMOUNT = Pattern.compile(
            "(" + Numbers.NUMBER + ") ?(kg|dag|dkg|g|ml|l|kilogram\\w*|gram\\w*|mililitr\\w*|litr\\w*)\\b");
    private static final Pattern NUMBER = Pattern.compile(Numbers.NUMBER);
    private static final Pattern PERCENT = Pattern.compile("\\d+(?:[.,]\\d+)? ?%");
    private static final Pattern PACKAGE = Pattern.compile("\\b(?:pusz|opak|pacz|sloi|karton|kost|butel|toreb)");
    /** "2 x " przed wagą jednej sztuki. */
    private static final Pattern MULTIPLIER = Pattern.compile("(" + Numbers.NUMBER + ") ?[x×*] ?$");
    private static final Pattern LINE_AMOUNT = Pattern.compile(METRIC_AMOUNT.pattern()
            + "|(?:" + Numbers.NUMBER + ") ?(?:" + String.join("|", HOUSEHOLD.keySet()) + "|pusz|opak|sloi|garsc)");
    /** „Liczba porcji: około 1650 ml” to nie składnik. */
    private static final Pattern SERVINGS = Pattern.compile("\\bporcj");
    /** Dłuższy wiersz to raczej zdanie z przygotowania. */
    private static final int MAX_LINE_WORDS = 10;
    private static final Pattern IGNORED = Pattern.compile("ok|okolo|szt\\w*|duz\\w*|mal\\w*|sredni\\w*|plask\\w*|czubat\\w*");

    /** Czy wiersz wygląda jak pozycja z listy składników, np. „200 g kraba”, „mleko 2 szklanki”. */
    static boolean isIngredientLine(String line) {
        String normalized = Numbers.normalize(line);
        return PolishWords.split(line).size() <= MAX_LINE_WORDS && LINE_AMOUNT.matcher(normalized).find()
                && !SERVINGS.matcher(normalized).find();
    }

    /** {@code name} to nazwa składnika, którą model czasem powtarza w ilości. */
    static Optional<Quantity> read(String text, String name) {
        String normalized = PERCENT.matcher(Numbers.normalize(text)).replaceAll(" ");
        if (!Numbers.hasRange(normalized)) {
            return readSingle(normalized, name);
        }
        String averaged = Numbers.averageRanges(normalized);
        return Numbers.hasRange(averaged) ? Optional.empty() : readSingle(averaged, name).map(Quantity::fromRange);
    }

    /** Szacunek modelu dla miary, której nie da się przeliczyć. Pusty, gdy liczba jest niewiarygodna. */
    static Optional<Quantity> fromModel(BigDecimal amount, Unit unit) {
        if (amount == null || unit == null || amount.compareTo(unit == Unit.PIECE ? MAX_PIECES : MAX_GRAMS) > 0) {
            return Optional.empty();
        }
        return create(amount, Measure.of(1, unit), true);
    }

    /** Połowy sztuki nie da się kupić, więc "2-3" to 3 sztuki. "1/2-1" zostaje ułamkiem. */
    private static Quantity fromRange(Quantity average) {
        boolean whole = average.unit() == Unit.PIECE && average.amount().compareTo(BigDecimal.ONE) > 0;
        return new Quantity(whole ? average.amount().setScale(0, RoundingMode.HALF_UP) : average.amount(), average.unit(), true);
    }

    private static Optional<Quantity> readSingle(String normalized, String name) {
        Matcher metric = METRIC_AMOUNT.matcher(normalized);
        if (metric.find()) {
            return readMetric(normalized, metric);
        }
        List<BigDecimal> numbers = NUMBER.matcher(normalized).results().map(result -> Numbers.parse(result.group())).toList();
        if (numbers.size() > 1) {
            return Optional.empty();
        }
        List<String> nameStems = PolishWords.stems(name);
        List<String> words = new ArrayList<>(PolishWords.split(NUMBER.matcher(normalized).replaceAll(" ")));
        words.removeIf(word -> IGNORED.matcher(word).matches() || nameStems.containsAll(PolishWords.stems(word)));
        if (words.isEmpty()) {
            return numbers.isEmpty() ? Optional.empty() : create(numbers.getFirst(), Measure.of(1, Unit.PIECE), false);
        }
        return HOUSEHOLD.entrySet().stream()
                .filter(measure -> words.getFirst().startsWith(measure.getKey()))
                .findFirst()
                .flatMap(measure -> create(
                        numbers.isEmpty() ? BigDecimal.ONE : numbers.getFirst(), measure.getValue(), true));
    }

    /**
     * "2 puszki po 400 g" to 800 g, a "2 opakowania (2 x 15 g)" to 30 g, ale "2 puszki (400 g)" jest niejasne.
     * Poza tym waga dotyczy całości.
     */
    private static Optional<Quantity> readMetric(String text, Matcher metric) {
        String unit = metric.group(2);
        Measure measure = METRIC.get(unit.length() <= 3 ? unit
                : unit.startsWith("k") ? "kg" : unit.startsWith("g") ? "g" : unit.startsWith("m") ? "ml" : "l");
        BigDecimal amount = Numbers.parse(metric.group(1));
        String before = text.substring(0, metric.start());
        Matcher multiplier = MULTIPLIER.matcher(before);
        Matcher count = NUMBER.matcher(before);
        if (multiplier.find()) {
            BigDecimal pieces = Numbers.parse(multiplier.group(1));
            count.find();
            // Przy "3 opakowania (2 x 15 g)" nie wiadomo, czy to 30 g, czy 90 g.
            if (count.start() != multiplier.start() && Numbers.parse(count.group()).compareTo(pieces) != 0) {
                return Optional.empty();
            }
            amount = amount.multiply(pieces);
        } else if (count.find() && PACKAGE.matcher(before).find()) {
            BigDecimal packages = Numbers.parse(count.group());
            if (before.endsWith("po ")) {
                amount = amount.multiply(packages);
            } else if (packages.compareTo(BigDecimal.ONE) != 0) {
                return Optional.empty();
            }
        }
        return metric.find() ? Optional.empty() : create(amount, measure, false);
    }

    /** Zakres i dokładność takie, jakie przyjmuje zapis przepisu. */
    private static Optional<Quantity> create(BigDecimal count, Measure measure, boolean estimated) {
        BigDecimal amount = count.multiply(measure.amount()).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros();
        if (amount.signum() <= 0 || amount.compareTo(BigDecimal.valueOf(1_000_000)) >= 0) {
            return Optional.empty();
        }
        return Optional.of(new Quantity(amount.scale() < 0 ? amount.setScale(0) : amount, measure.unit(), estimated));
    }
}
