package pl.mpospieszynski.mealplanner.evaluation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pl.mpospieszynski.mealplanner.catalog.IngredientRecognizer.Answer;
import pl.mpospieszynski.mealplanner.catalog.IngredientRecognizer.Verdict;
import pl.mpospieszynski.mealplanner.evaluation.RecognizerResult.Outcome;

class RecognizerResultTests {

    private static final List<String> CATALOG = List.of("jajko", "mleko");

    @ParameterizedTest
    @CsvSource({
            "jajko, SAME, jajko, CORRECT",
            "jajko, SAME, mleko, WRONG_MERGE",
            "jajko, SAME, masło, UNCERTAIN",
            "jajko, SAME, , UNCERTAIN",
            "jajko, NEW, , MISSED",
            "jajko, UNCERTAIN, jajko, UNCERTAIN",
            "NOWY, NEW, , CORRECT",
            "NOWY, SAME, mleko, WRONG_MERGE",
            "NOWY, UNCERTAIN, mleko, UNCERTAIN"})
    void comparesAnswerWithExpectation(String expected, Verdict verdict, String ingredient, Outcome outcome) {
        assertThat(result(expected, verdict, ingredient).outcome()).isEqualTo(outcome);
    }

    @Test
    void reportCountsOutcomesAndListsUnexpectedAnswers() {
        String report = RecognizerReport.render(List.of(
                        result("jajko", Verdict.SAME, "jajko"),
                        result("jajko", Verdict.NEW, null),
                        result("NOWY", Verdict.SAME, "mleko"),
                        new RecognizerResult("a.csv", "nazwa", "NOWY", null, Outcome.NOT_ASKED)),
                "model", "Koszt: 0.", "2026-12-31");

        assertThat(report)
                .contains("| `a.csv` | 1/2 | 0/2 | 1 | 0 | 1 |")
                .contains("| nazwa | NOWY | SAME mleko | WRONG_MERGE |")
                .contains("| nazwa | NOWY | - | NOT_ASKED |")
                .doesNotContain("SAME jajko");
    }

    private static RecognizerResult result(String expected, Verdict verdict, String ingredient) {
        return RecognizerResult.of("a.csv", "nazwa", expected, new Answer(verdict, ingredient), CATALOG);
    }
}
