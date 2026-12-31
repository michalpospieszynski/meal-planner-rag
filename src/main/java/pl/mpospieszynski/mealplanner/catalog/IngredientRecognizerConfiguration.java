package pl.mpospieszynski.mealplanner.catalog;

import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.Assert;

/** Agent składników ma własny model i klucz, niezależne od modeli do innych zadań. */
@Configuration(proxyBeanMethods = false)
class IngredientRecognizerConfiguration {

    // Podany wprost, bo inaczej biblioteka użyłaby zmiennej ANTHROPIC_BASE_URL, ustawianej też dla innych narzędzi.
    private static final String BASE_URL = "https://api.anthropic.com";

    @Bean
    @ConditionalOnBooleanProperty("mealplanner.ingredient-recognizer.enabled")
    IngredientRecognizer ingredientRecognizer(
            @Value("${mealplanner.ingredient-recognizer.model}") String model,
            @Value("${mealplanner.ingredient-recognizer.api-key}") String apiKey,
            ObservationRegistry observationRegistry) {
        Assert.hasText(apiKey, "Set MEALPLANNER_ANTHROPIC_API_KEY to use the ingredient recognizer");
        return new AnthropicIngredientRecognizer(
                AnthropicChatOptions.builder().model(model).apiKey(apiKey).baseUrl(BASE_URL).build(),
                observationRegistry);
    }
}
