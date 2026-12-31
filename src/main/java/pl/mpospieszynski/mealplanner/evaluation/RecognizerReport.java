package pl.mpospieszynski.mealplanner.evaluation;

import java.util.List;
import java.util.function.Predicate;
import pl.mpospieszynski.mealplanner.evaluation.RecognizerResult.Outcome;

/** Raport z pomiaru agenta składników w formacie Markdown. */
final class RecognizerReport {

    private RecognizerReport() {
    }

    static String render(List<RecognizerResult> results, String model, String usage, String date) {
        StringBuilder report = new StringBuilder("""
                # Rozpoznawanie składników: `%s`

                Data: %s. %s

                | Zbiór | Rozpoznane odmiany | Rozpoznane nowe | Błędne połączenia | Niepewne | Bez odpowiedzi |
                |---|---|---|---|---|---|
                """.formatted(model, date, usage));
        results.stream().map(RecognizerResult::file).distinct().forEach(file -> {
            List<RecognizerResult> chosen = results.stream().filter(result -> result.file().equals(file)).toList();
            report.append("| `%s` | %s | %s | %d | %d | %d |%n".formatted(file,
                    share(chosen, result -> !result.expectsNew()),
                    share(chosen, RecognizerResult::expectsNew),
                    count(chosen, Outcome.WRONG_MERGE),
                    count(chosen, Outcome.UNCERTAIN),
                    count(chosen, Outcome.FAILED) + count(chosen, Outcome.NOT_ASKED)));
        });
        report.append("\n## Odpowiedzi inne niż oczekiwane\n| Nazwa | Oczekiwane | Odpowiedź | Wynik |\n|---|---|---|---|\n");
        results.stream().filter(result -> result.outcome() != Outcome.CORRECT).forEach(result ->
                report.append("| %s | %s | %s | %s |%n".formatted(result.name(), result.expected(),
                        result.answer() == null ? "-" : result.answer().verdict() + " " + result.answer().ingredient(),
                        result.outcome())));
        return report.toString().replace(System.lineSeparator(), "\n");
    }

    private static String share(List<RecognizerResult> results, Predicate<RecognizerResult> group) {
        List<RecognizerResult> chosen = results.stream().filter(group).toList();
        return count(chosen, Outcome.CORRECT) + "/" + chosen.size();
    }

    private static long count(List<RecognizerResult> results, Outcome outcome) {
        return results.stream().filter(result -> result.outcome() == outcome).count();
    }
}
