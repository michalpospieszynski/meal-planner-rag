package pl.mpospieszynski.mealplanner.catalog;

import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Co minutę sprawdza, czy nowy składnik z przepisu to inna nazwa znanego, np. "cukier biały". Pyta dopiero o składniki
 * z szacunkiem, bo bez alergenów nie dałoby się sprawdzić, czy połączenie jest bezpieczne.
 */
@Component
@EnableScheduling
@ConditionalOnWebApplication
@ConditionalOnBooleanProperty("mealplanner.ingredient-recognizer.enabled")
class IngredientRecognitionJob {

    private static final Logger log = LoggerFactory.getLogger(IngredientRecognitionJob.class);

    private final IngredientRecognitionService recognitionService;
    private final IngredientService ingredientService;

    IngredientRecognitionJob(IngredientRecognitionService recognitionService, IngredientService ingredientService) {
        this.recognitionService = recognitionService;
        this.ingredientService = ingredientService;
    }

    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
    void recognizeNew() {
        for (Ingredient ingredient : recognitionService.findToRecognize()) {
            try {
                recognitionService.recognize(ingredient.id());
            } catch (RuntimeException exception) {
                // Jeden zły składnik nie zatrzymuje pozostałych. Kolejne próby są coraz rzadsze, bo pytania są płatne.
                log.warn("Could not recognize ingredient '{}'", ingredient.name(), exception);
                ingredientService.postponeEstimate(ingredient.name());
            }
        }
    }
}
