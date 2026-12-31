package pl.mpospieszynski.mealplanner.evaluation;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.catalog.SearchMode;

/** Mierzy wyszukiwanie po starcie aplikacji i zapisuje raport, tylko w profilu {@code evaluate}. */
@Component
@Profile("evaluate")
class SearchEvaluationRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SearchEvaluationRunner.class);

    private final SearchEvaluator evaluator;
    private final Path recipesFile;
    private final Path ingredientsFile;
    private final Path queriesFile;
    private final Path reportsDirectory;
    private final SearchMode searchMode;
    private final String reranker;
    private final String rerankerModel;
    private final String model;
    private final boolean includeIngredients;
    private final String queryPrefix;

    SearchEvaluationRunner(
            SearchEvaluator evaluator,
            @Value("${mealplanner.evaluation.recipes-file}") Path recipesFile,
            @Value("${mealplanner.evaluation.ingredients-file}") Path ingredientsFile,
            @Value("${mealplanner.evaluation.queries-file}") Path queriesFile,
            @Value("${mealplanner.evaluation.reports-directory}") Path reportsDirectory,
            @Value("${mealplanner.search.mode}") SearchMode searchMode,
            @Value("${mealplanner.search.reranker}") String reranker,
            @Value("${spring.ai.ollama.decision.model}") String decisionModel,
            @Value("${mealplanner.search.cross-encoder.model}") String crossEncoderModel,
            @Value("${spring.ai.ollama.embedding.model}") String model,
            @Value("${mealplanner.embedding.include-ingredients}") boolean includeIngredients,
            @Value("${mealplanner.embedding.query-prefix}") String queryPrefix) {
        this.evaluator = evaluator;
        this.recipesFile = recipesFile;
        this.ingredientsFile = ingredientsFile;
        this.queriesFile = queriesFile;
        this.reportsDirectory = reportsDirectory;
        this.searchMode = searchMode;
        this.reranker = reranker;
        this.rerankerModel = reranker.equals("cross-encoder") ? crossEncoderModel : decisionModel;
        this.model = model;
        this.includeIngredients = includeIngredients;
        this.queryPrefix = queryPrefix;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        String commit = currentCommit();
        String report = SearchReport.render(
                evaluator.evaluate(recipesFile, ingredientsFile, queriesFile),
                switch (searchMode) {
                    case VECTOR -> "Wyszukiwanie wektorowe";
                    case FULL_TEXT -> "Wyszukiwanie pełnotekstowe";
                    case HYBRID -> "Wyszukiwanie hybrydowe (RRF)";
                } + (reranks() ? " i reranking" : ""),
                settings(),
                LocalDate.now().toString(),
                commit);
        Path reportFile = reportsDirectory.resolve(reportName());
        Files.createDirectories(reportsDirectory);
        Files.writeString(reportFile, report);
        log.info("Evaluation finished, report saved in {}", reportFile);
    }

    private Map<String, String> settings() {
        Map<String, String> settings = new LinkedHashMap<>();
        settings.put("filtr SQL", "warunki z `queries.json`, odczytane z zapytań przez człowieka");
        if (searchMode != SearchMode.VECTOR) {
            settings.put("słowa szukane w", "tytule, składnikach i opisie, w tej kolejności ważności");
        }
        if (searchMode != SearchMode.FULL_TEXT) {
            settings.put("model embeddingów", "`" + model + "`");
            settings.put("wektor przepisu obejmuje", includeIngredients ? "tytuł, składniki i opis" : "tytuł i opis");
            settings.put("tekst przed zapytaniem",
                    queryPrefix.isEmpty() ? "brak" : "`" + queryPrefix.replace("\n", "\\n") + "`");
        }
        if (reranks()) {
            settings.put("reranker", "`" + rerankerModel + "` (" + reranker + ")");
        }
        return settings;
    }

    private boolean reranks() {
        return !reranker.equals("none");
    }

    /** Osobny plik dla każdego wariantu, np. {@code full-text.md} albo {@code vector-bge-m3-ingredients.md}. */
    private String reportName() {
        return searchName() + (reranks() ? "-rerank-" + fileName(rerankerModel) : "") + ".md";
    }

    private String searchName() {
        if (searchMode == SearchMode.FULL_TEXT) {
            return "full-text";
        }
        return (searchMode == SearchMode.HYBRID ? "hybrid-" : "vector-")
                + fileName(model) + (includeIngredients ? "-ingredients" : "");
    }

    private static String fileName(String model) {
        return model.replaceAll("[^a-zA-Z0-9.]+", "-");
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
