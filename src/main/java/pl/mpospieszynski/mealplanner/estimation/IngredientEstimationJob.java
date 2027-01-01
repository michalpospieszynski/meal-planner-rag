package pl.mpospieszynski.mealplanner.estimation;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.catalog.IngredientService;
import pl.mpospieszynski.mealplanner.catalog.ProductService;

/**
 * Co minutę uzupełnia składniki, które przyszły z przepisami. Szuka ich w bazie, więc zapis przepisu nie czeka na model,
 * a po awarii lub ponownym uruchomieniu nic nie ginie. Nie działa w importach i pomiarach, bo te nie są aplikacją WWW.
 */
@Component
@EnableScheduling
@ConditionalOnWebApplication
@ConditionalOnBooleanProperty("mealplanner.ingredient-estimator.enabled")
class IngredientEstimationJob {

    private static final Logger LOG = LoggerFactory.getLogger(IngredientEstimationJob.class);

    private final IngredientService ingredientService;
    private final ProductService productService;
    private final IngredientEstimator estimator;
    private final PackageEstimator packageEstimator;

    IngredientEstimationJob(
            IngredientService ingredientService, ProductService productService,
            IngredientEstimator estimator, PackageEstimator packageEstimator) {
        this.ingredientService = ingredientService;
        this.productService = productService;
        this.estimator = estimator;
        this.packageEstimator = packageEstimator;
    }

    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
    void estimateNew() {
        estimateAll("ingredient", ingredientService.findNamesToEstimate(),
                name -> ingredientService.saveEstimate(name, estimator.estimate(name)));
    }

    /** Obejmuje też składniki opisane wcześniej, zanim aplikacja pytała o opakowania. */
    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
    void estimatePackages() {
        estimateAll("package of", productService.findNamesToEstimate(),
                name -> productService.saveEstimate(name, packageEstimator.estimate(name)));
    }

    private void estimateAll(String what, List<String> names, Consumer<String> estimate) {
        for (String name : names) {
            try {
                estimate.accept(name);
                LOG.info("Estimated {} '{}'", what, name);
            } catch (RuntimeException exception) {
                // Jeden zły składnik nie zatrzymuje pozostałych. Kolejne próby są coraz rzadsze, bo pytania są płatne.
                LOG.warn("Could not estimate {} '{}'", what, name, exception);
                ingredientService.postponeEstimate(name);
            }
        }
    }
}
