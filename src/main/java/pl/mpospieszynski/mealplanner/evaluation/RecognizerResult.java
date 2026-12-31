package pl.mpospieszynski.mealplanner.evaluation;

import java.util.List;
import pl.mpospieszynski.mealplanner.catalog.IngredientRecognizer.Answer;
import pl.mpospieszynski.mealplanner.catalog.IngredientRecognizer.Verdict;

/** Wynik dla jednej nazwy. {@code expected} to znany składnik albo {@link #NEW}. */
record RecognizerResult(String file, String name, String expected, Answer answer, Outcome outcome) {

    static final String NEW = "NOWY";

    /** Aplikacja łączy składniki tylko po odpowiedzi SAME, więc tylko {@code WRONG_MERGE} psuje dane. */
    enum Outcome {
        CORRECT, WRONG_MERGE, MISSED, UNCERTAIN, FAILED, NOT_ASKED
    }

    /** Odpowiedź SAME z nazwą spoza listy aplikacja traktuje jak niepewną, więc tu jest tak samo. */
    static RecognizerResult of(String file, String name, String expected, Answer answer, List<String> catalog) {
        Outcome outcome;
        if (answer.verdict() == Verdict.UNCERTAIN
                || answer.verdict() == Verdict.SAME
                        && (answer.ingredient() == null || !catalog.contains(answer.ingredient()))) {
            outcome = Outcome.UNCERTAIN;
        } else if (answer.verdict() == Verdict.NEW) {
            outcome = isNew(expected) ? Outcome.CORRECT : Outcome.MISSED;
        } else {
            outcome = expected.equals(answer.ingredient()) ? Outcome.CORRECT : Outcome.WRONG_MERGE;
        }
        return new RecognizerResult(file, name, expected, answer, outcome);
    }

    boolean expectsNew() {
        return isNew(expected);
    }

    boolean asked() {
        return outcome != Outcome.NOT_ASKED;
    }

    private static boolean isNew(String expected) {
        return expected.equals(NEW);
    }
}
