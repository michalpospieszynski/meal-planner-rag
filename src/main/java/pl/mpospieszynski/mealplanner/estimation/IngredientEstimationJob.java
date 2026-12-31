package pl.mpospieszynski.mealplanner.estimation;

import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.catalog.IngredientService;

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
    private final IngredientEstimator estimator;

    IngredientEstimationJob(IngredientService ingredientService, IngredientEstimator estimator) {
        this.ingredientService = ingredientService;
        this.estimator = estimator;
    }

    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
    void estimateNew() {
        for (String name : ingredientService.findNamesToEstimate()) {
            try {
                ingredientService.saveEstimate(name, estimator.estimate(name));
                LOG.info("Estimated ingredient '{}'", name);
            } catch (RuntimeException exception) {
                // Jeden zły składnik nie zatrzymuje pozostałych. Kolejne próby są coraz rzadsze, bo pytania są płatne.
                LOG.warn("Could not estimate ingredient '{}'", name, exception);
                ingredientService.postponeEstimate(name);
            }
        }
    }
}
