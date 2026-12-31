package pl.mpospieszynski.mealplanner.evaluation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.catalog.IngredientDetails;
import pl.mpospieszynski.mealplanner.catalog.IngredientEstimate;
import pl.mpospieszynski.mealplanner.catalog.NewNutrition;
import pl.mpospieszynski.mealplanner.estimation.IngredientEstimator;
import pl.mpospieszynski.mealplanner.language.LanguageModel;
import tools.jackson.databind.json.JsonMapper;

/** Porównuje szacunki modelu z danymi z plików i zapisuje raport, tylko w profilu {@code evaluate-estimator}. */
@Component
@Profile("evaluate-estimator")
class EstimatorEvaluationRunner implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(EstimatorEvaluationRunner.class);

    /** Limit kosztu może zostać przekroczony najwyżej o tyle pytań. */
    private static final int THREADS = 8;

    private final IngredientEstimator estimator;
    private final LanguageModel languageModel;
    private final ModelCost cost;
    private final JsonMapper jsonMapper;
    private final Path ingredientsFile;
    private final Path nutritionFile;
    private final Path reportsDirectory;
    private final int maxQuestions;

    EstimatorEvaluationRunner(
            IngredientEstimator estimator, LanguageModel languageModel, ModelCost cost, JsonMapper jsonMapper,
            @Value("${mealplanner.evaluation.ingredients-file}") Path ingredientsFile,
            @Value("${mealplanner.evaluation.nutrition-file}") Path nutritionFile,
            @Value("${mealplanner.evaluation.reports-directory}") Path reportsDirectory,
            @Value("${mealplanner.evaluation.max-questions}") int maxQuestions) {
        this.estimator = estimator;
        this.languageModel = languageModel;
        this.cost = cost;
        this.jsonMapper = jsonMapper;
        this.ingredientsFile = ingredientsFile;
        this.nutritionFile = nutritionFile;
        this.reportsDirectory = reportsDirectory;
        this.maxQuestions = maxQuestions;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        List<IngredientDetails> ingredients =
                List.of(jsonMapper.readValue(ingredientsFile.toFile(), IngredientDetails[].class));
        Map<String, NewNutrition> nutrition = new HashMap<>();
        for (NewNutrition item : jsonMapper.readValue(nutritionFile.toFile(), NewNutrition[].class)) {
            nutrition.put(item.ingredient(), item);
        }
        List<EstimatorResult> results = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(THREADS)) {
            List<Future<EstimatorResult>> futures = ingredients.stream().limit(maxQuestions)
                    .map(item -> executor.submit(() ->
                            new EstimatorResult(item, nutrition.get(item.name()), ask(item.name()))))
                    .toList();
            for (Future<EstimatorResult> future : futures) {
                results.add(future.get());
            }
        }
        String report = EstimatorReport.render(results, languageModel.model(), cost.usage(), LocalDate.now().toString());
        LOG.info("{}", report);
        if (results.size() == ingredients.size()) {
            Files.createDirectories(reportsDirectory);
            Files.writeString(
                    reportsDirectory.resolve("estimator-" + languageModel.model().replace(':', '-') + ".md"), report);
        }
    }

    /** Zwraca {@code null}, gdy nie ma wiarygodnej odpowiedzi. */
    private IngredientEstimate ask(String name) {
        if (cost.limitReached()) {
            return null;
        }
        try {
            return estimator.estimate(name);
        } catch (RuntimeException exception) {
            LOG.warn("No estimate for '{}'", name, exception);
            return null;
        }
    }
}
