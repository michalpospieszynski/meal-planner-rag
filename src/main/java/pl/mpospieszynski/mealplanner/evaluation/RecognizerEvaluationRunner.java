package pl.mpospieszynski.mealplanner.evaluation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.catalog.IngredientRecognizer;
import pl.mpospieszynski.mealplanner.evaluation.RecognizerResult.Outcome;

/**
 * Mierzy agenta składników na nazwach z plików CSV i zapisuje raport, tylko w profilu {@code evaluate-recognizer}.
 * Pytania są płatne, więc przestaje pytać, gdy koszt dojdzie do limitu.
 */
@Component
@Profile("evaluate-recognizer")
class RecognizerEvaluationRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RecognizerEvaluationRunner.class);

    /** Tyle pytań naraz: szybciej, a limit kosztu może zostać przekroczony najwyżej o kilka pytań. */
    private static final int THREADS = 4;

    private final IngredientRecognizer recognizer;
    private final ModelCost cost;
    private final Path directory;
    private final Path reportsDirectory;
    private final int maxQuestions;

    RecognizerEvaluationRunner(
            IngredientRecognizer recognizer,
            ModelCost cost,
            @Value("${mealplanner.evaluation.aliases-directory}") Path directory,
            @Value("${mealplanner.evaluation.reports-directory}") Path reportsDirectory,
            @Value("${mealplanner.evaluation.max-questions}") int maxQuestions) {
        this.recognizer = recognizer;
        this.cost = cost;
        this.directory = directory;
        this.reportsDirectory = reportsDirectory;
        this.maxQuestions = maxQuestions;
    }

    private record Case(String file, String name, String expected) {
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        List<String> catalog = Files.readAllLines(directory.resolve("catalog.txt")).stream()
                .filter(name -> !name.isBlank()).toList();
        List<Case> cases = new ArrayList<>();
        for (String file : List.of("cases.csv", "cases-2.csv")) {
            Files.readAllLines(directory.resolve(file)).stream().skip(1)
                    .map(line -> new Case(file, line.substring(0, line.lastIndexOf(',')),
                            line.substring(line.lastIndexOf(',') + 1)))
                    .forEach(cases::add);
        }
        List<RecognizerResult> results = ask(cases.stream().limit(maxQuestions).toList(), catalog);
        String usage = cost.usage();
        log.info("{} of {} questions asked. {}", results.stream().filter(RecognizerResult::asked).count(), cases.size(), usage);
        results.stream().filter(result -> result.outcome() != Outcome.CORRECT).forEach(result -> log.info("{}", result));
        if (results.size() == cases.size()) {
            save(RecognizerReport.render(results, recognizer.model(), usage, LocalDate.now().toString()));
        }
    }

    private List<RecognizerResult> ask(List<Case> cases, List<String> catalog) throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(THREADS)) {
            List<Future<RecognizerResult>> futures = cases.stream()
                    .map(item -> executor.submit(() -> ask(item, catalog))).toList();
            List<RecognizerResult> results = new ArrayList<>();
            for (Future<RecognizerResult> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }

    private RecognizerResult ask(Case item, List<String> catalog) {
        if (cost.limitReached()) {
            return new RecognizerResult(item.file(), item.name(), item.expected(), null, Outcome.NOT_ASKED);
        }
        try {
            return RecognizerResult.of(item.file(), item.name(), item.expected(),
                    recognizer.recognize(item.name(), catalog), catalog);
        } catch (NonTransientAiException exception) {
            log.error("No answer for '{}'", item.name(), exception);
            return new RecognizerResult(item.file(), item.name(), item.expected(), null, Outcome.FAILED);
        }
    }

    private void save(String report) throws IOException {
        Files.createDirectories(reportsDirectory);
        Path file = reportsDirectory.resolve("recognizer-" + recognizer.model() + ".md");
        Files.writeString(file, report);
        log.info("Report saved in {}", file);
    }
}
