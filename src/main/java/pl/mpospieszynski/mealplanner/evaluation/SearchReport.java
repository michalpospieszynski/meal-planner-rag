package pl.mpospieszynski.mealplanner.evaluation;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import pl.mpospieszynski.mealplanner.evaluation.SearchEvaluator.Result;

/** Zamienia wyniki pomiaru na raport w Markdownie. */
final class SearchReport {

    private static final Locale POLISH = Locale.of("pl");

    private SearchReport() {
    }

    static String render(
            List<Result> results, String title, Map<String, String> settings, String date, String commit) {
        List<Result> answered = results.stream().filter(result -> result.query().hasAnswer()).toList();
        List<Double> times = results.stream().map(Result::millis).toList();
        StringBuilder settingLines = new StringBuilder();
        settings.forEach((name, value) -> settingLines.append("- %s: %s\n".formatted(name, value)));
        StringBuilder report = new StringBuilder("""
                # %s

                Plik tworzy profil `evaluate`, nie edytuj go ręcznie. Opis miar: `docs/ewaluacja.md`.

                - data: %s, commit: %s
                %s- czas całego zapytania: p50 %s ms, p95 %s ms

                ## Wyniki
                | Zapytania | Liczba | Recall@20 | nDCG@10 | MRR@10 |
                |---|---|---|---|---|
                """.formatted(title, date, commit, settingLines,
                number(SearchMetrics.percentile(times, 50), 0), number(SearchMetrics.percentile(times, 95), 0)));
        appendRow(report, "część `test` (do raportu)", answered, query -> query.split().equals("test"));
        appendRow(report, "część `dev` (do ulepszania)", answered, query -> query.split().equals("dev"));
        appendRow(report, "wszystkie: proste", answered, query -> query.type().equals("simple"));
        appendRow(report, "wszystkie: z kilkoma warunkami", answered, query -> query.type().equals("multi"));
        appendRow(report, "wszystkie: z negacją", answered, query -> query.type().equals("negation"));
        appendRow(report, "wszystkie: nieprecyzyjne", answered, query -> query.type().equals("vague"));

        report.append("""

                ## Punkty najlepszego wyniku
                Pokazują, czy po samych punktach da się poznać, że nie mamy pasującego przepisu. 0 oznacza brak wyników.
                Skala zależy od sposobu wyszukiwania, więc nie porównuj jej między raportami.

                | Zapytania z `dev` | Najniższe | Mediana | Najwyższe |
                |---|---|---|---|
                """);
        appendScore(report, "z pasującym przepisem", results, EvaluationQuery::hasAnswer);
        appendScore(report, "bez pasującego przepisu", results, query -> !query.hasAnswer());

        report.append("""

                ## Zapytania z części `dev`
                Szczegółów części `test` celowo nie ma, żeby niczego pod nią nie stroić.

                | Zapytanie | Recall@20 | nDCG@10 | Pierwsze trzy wyniki (ocena) |
                |---|---|---|---|
                """);
        for (Result result : results) {
            EvaluationQuery query = result.query();
            if (query.split().equals("dev")) {
                report.append("| %s | %s | %s | %s |\n".formatted(
                        query.query(),
                        query.hasAnswer() ? number(recall(result), 2) : "-",
                        query.hasAnswer() ? number(ndcg(result), 2) : "-",
                        String.join(", ", result.found().stream().limit(3)
                                .map(key -> key + " (" + query.grade(key) + ")").toList())));
            }
        }
        return report.toString();
    }

    private static void appendRow(
            StringBuilder report, String name, List<Result> results, Predicate<EvaluationQuery> filter) {
        List<Result> selected = results.stream().filter(result -> filter.test(result.query())).toList();
        report.append("| %s | %d | %s | %s | %s |\n".formatted(
                name,
                selected.size(),
                average(selected, SearchReport::recall),
                average(selected, SearchReport::ndcg),
                average(selected, result -> SearchMetrics.reciprocalRank(result.query(), result.found(), 10))));
    }

    private static void appendScore(
            StringBuilder report, String name, List<Result> results, Predicate<EvaluationQuery> filter) {
        List<Double> values = results.stream()
                .filter(result -> result.query().split().equals("dev") && filter.test(result.query()))
                .map(Result::topScore)
                .toList();
        report.append("| %s | %s | %s | %s |\n".formatted(
                name,
                number(values.stream().min(Double::compare).orElseThrow(), 3),
                number(SearchMetrics.percentile(values, 50), 3),
                number(values.stream().max(Double::compare).orElseThrow(), 3)));
    }

    private static double recall(Result result) {
        return SearchMetrics.recall(result.query(), result.found(), 20);
    }

    private static double ndcg(Result result) {
        return SearchMetrics.ndcg(result.query(), result.found(), 10);
    }

    private static String average(List<Result> results, ToDoubleFunction<Result> metric) {
        return number(results.stream().mapToDouble(metric).average().orElseThrow(), 3);
    }

    private static String number(double value, int decimals) {
        return String.format(POLISH, "%." + decimals + "f", value);
    }
}
