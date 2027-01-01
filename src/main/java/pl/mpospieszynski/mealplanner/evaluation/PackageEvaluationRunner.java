package pl.mpospieszynski.mealplanner.evaluation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.catalog.NewProduct;
import pl.mpospieszynski.mealplanner.catalog.PackageEstimate;
import pl.mpospieszynski.mealplanner.estimation.PackageEstimator;
import pl.mpospieszynski.mealplanner.language.LanguageModel;
import tools.jackson.databind.json.JsonMapper;

/** Porównuje opakowania podane przez model z katalogiem produktów i zapisuje raport, tylko w profilu {@code evaluate-packages}. */
@Component
@Profile("evaluate-packages")
class PackageEvaluationRunner implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(PackageEvaluationRunner.class);

    /** Limit kosztu może zostać przekroczony najwyżej o tyle pytań. */
    private static final int THREADS = 8;

    /** {@code estimate} to {@code null}, gdy nie ma wiarygodnej odpowiedzi. */
    record Result(String ingredient, List<NewProduct> products, PackageEstimate estimate) {

        boolean isSold() {
            return estimate != null && estimate.amount() != null;
        }

        boolean isSameUnit() {
            return isSold() && products.stream().anyMatch(product -> product.packageUnit() == estimate.unit());
        }

        /** Sklepy mają różne opakowania tego samego, więc wystarcza wielkość bliska któremukolwiek. */
        boolean isCloseAmount() {
            return isSold() && products.stream().filter(product -> product.packageUnit() == estimate.unit())
                    .mapToDouble(product -> estimate.amount().doubleValue() / product.packageAmount().doubleValue())
                    .anyMatch(ratio -> ratio >= 1 / 1.5 && ratio <= 1.5);
        }

        boolean isSameDurability() {
            return isSold() && estimate.durable().equals(products.getFirst().durable());
        }
    }

    private final PackageEstimator estimator;
    private final LanguageModel languageModel;
    private final ModelCost cost;
    private final JsonMapper jsonMapper;
    private final Path productsFile;
    private final Path reportsDirectory;
    private final int maxQuestions;

    PackageEvaluationRunner(
            PackageEstimator estimator, LanguageModel languageModel, ModelCost cost, JsonMapper jsonMapper,
            @Value("${mealplanner.evaluation.products-file}") Path productsFile,
            @Value("${mealplanner.evaluation.reports-directory}") Path reportsDirectory,
            @Value("${mealplanner.evaluation.max-questions}") int maxQuestions) {
        this.estimator = estimator;
        this.languageModel = languageModel;
        this.cost = cost;
        this.jsonMapper = jsonMapper;
        this.productsFile = productsFile;
        this.reportsDirectory = reportsDirectory;
        this.maxQuestions = maxQuestions;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        Map<String, List<NewProduct>> products =
                Stream.of(jsonMapper.readValue(productsFile.toFile(), NewProduct[].class))
                        .collect(Collectors.groupingBy(NewProduct::ingredient, TreeMap::new, Collectors.toList()));
        List<Result> results = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(THREADS)) {
            List<Future<Result>> futures = products.entrySet().stream().limit(maxQuestions)
                    .map(item -> executor.submit(() -> new Result(item.getKey(), item.getValue(), ask(item.getKey()))))
                    .toList();
            for (Future<Result> future : futures) {
                results.add(future.get());
            }
        }
        String report = render(results, languageModel.model(), cost.usage(), LocalDate.now().toString());
        LOG.info("{}", report);
        if (results.size() == products.size()) {
            Files.createDirectories(reportsDirectory);
            Files.writeString(
                    reportsDirectory.resolve("packages-" + languageModel.model().replace(':', '-') + ".md"), report);
        }
    }

    private PackageEstimate ask(String name) {
        if (cost.limitReached()) {
            return null;
        }
        try {
            return estimator.estimate(name);
        } catch (RuntimeException exception) {
            LOG.warn("No package for '{}'", name, exception);
            return null;
        }
    }

    /** Katalog to częściowo prawdziwe produkty, a częściowo wcześniejsze szacunki, więc liczymy je osobno. */
    static String render(List<Result> results, String model, String usage, String date) {
        List<Result> real = results.stream()
                .map(result -> new Result(result.ingredient(),
                        result.products().stream().filter(product -> !product.estimated()).toList(), result.estimate()))
                .filter(result -> !result.products().isEmpty())
                .toList();
        StringBuilder report = new StringBuilder("""
                # Szacowanie opakowań: `%s`

                Data: %s. %s

                | Miara | Prawdziwe produkty | Cały katalog |
                |---|---|---|
                """.formatted(model, date, usage));
        row(report, "Wiarygodna odpowiedź", real, results, result -> result.estimate() != null);
        row(report, "Uznane za dostępne w supermarkecie", real, results, Result::isSold);
        row(report, "Ta sama jednostka", real, results, Result::isSameUnit);
        row(report, "Wielkość bliska (najwyżej 1,5 raza większa lub mniejsza)", real, results, Result::isCloseAmount);
        row(report, "Ta sama trwałość", real, results, Result::isSameDurability);
        report.append("""

                ## Różnice
                | Składnik | Katalog | Model |
                |---|---|---|
                """);
        results.stream().filter(result -> !result.isCloseAmount() || !result.isSameDurability()).forEach(result ->
                report.append("| %s | %s | %s |\n".formatted(
                        result.ingredient(),
                        result.products().stream()
                                .map(product -> describe(product.packageAmount() + " " + product.packageUnit(), product.durable())
                                        + (product.estimated() ? "" : " (prawdziwy)"))
                                .distinct().collect(Collectors.joining("; ")),
                        result.estimate() == null ? "brak odpowiedzi" : !result.isSold() ? "nie w supermarkecie"
                                : describe(result.estimate().amount() + " " + result.estimate().unit(),
                                        result.estimate().durable()))));
        return report.toString();
    }

    private static void row(
            StringBuilder report, String name, List<Result> real, List<Result> all, Predicate<Result> condition) {
        report.append("| %s | %d/%d | %d/%d |\n".formatted(name,
                real.stream().filter(condition).count(), real.size(), all.stream().filter(condition).count(), all.size()));
    }

    private static String describe(String size, boolean durable) {
        return size + (durable ? ", trwały" : ", nietrwały");
    }
}
