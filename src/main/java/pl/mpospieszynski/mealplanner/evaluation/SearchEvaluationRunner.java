package pl.mpospieszynski.mealplanner.evaluation;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Mierzy wyszukiwanie po starcie aplikacji i zapisuje raport, tylko w profilu {@code evaluate}. */
@Component
@Profile("evaluate")
class SearchEvaluationRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SearchEvaluationRunner.class);

    private final SearchEvaluator evaluator;
    private final Path recipesFile;
    private final Path queriesFile;
    private final Path reportFile;
    private final String model;

    SearchEvaluationRunner(
            SearchEvaluator evaluator,
            @Value("${mealplanner.evaluation.recipes-file}") Path recipesFile,
            @Value("${mealplanner.evaluation.queries-file}") Path queriesFile,
            @Value("${mealplanner.evaluation.report-file}") Path reportFile,
            @Value("${spring.ai.ollama.embedding.model}") String model) {
        this.evaluator = evaluator;
        this.recipesFile = recipesFile;
        this.queriesFile = queriesFile;
        this.reportFile = reportFile;
        this.model = model;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        String commit = currentCommit();
        String report = SearchReport.render(
                evaluator.evaluate(recipesFile, queriesFile), model, LocalDate.now().toString(), commit);
        Files.createDirectories(reportFile.toAbsolutePath().getParent());
        Files.writeString(reportFile, report);
        log.info("Evaluation finished, report saved in {}", reportFile);
    }

    /** Zaznacza niezapisane zmiany, bo wtedy sam commit nie wystarczy do powtórzenia pomiaru. */
    private static String currentCommit() throws InterruptedException {
        try {
            String commit = git("rev-parse", "--short", "HEAD");
            boolean clean = git("status", "--porcelain", "--", "src", "data", "evaluation/search", "pom.xml").isEmpty();
            return clean ? commit : commit + " i niezapisane zmiany";
        } catch (IOException exception) {
            log.warn("Cannot read the git commit: {}", exception.getMessage());
            return "nieznany";
        }
    }

    private static String git(String... arguments) throws IOException, InterruptedException {
        ProcessBuilder builder = new ProcessBuilder("git");
        builder.command().addAll(List.of(arguments));
        Process process = builder.redirectError(ProcessBuilder.Redirect.DISCARD).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
        if (process.waitFor() != 0) {
            throw new IOException("git " + arguments[0] + " failed");
        }
        return output;
    }
}
