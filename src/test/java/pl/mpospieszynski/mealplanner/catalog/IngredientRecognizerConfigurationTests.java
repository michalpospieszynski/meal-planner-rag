package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class IngredientRecognizerConfigurationTests {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withBean(ObservationRegistry.class, () -> ObservationRegistry.NOOP)
            .withUserConfiguration(IngredientRecognizerConfiguration.class);

    @Test
    void recognizerIsDisabledByDefault() {
        contextRunner.run(context -> assertThat(context).doesNotHaveBean(IngredientRecognizer.class));
    }

    @Test
    void enabledRecognizerNeedsKey() {
        contextRunner
                .withPropertyValues(
                        "mealplanner.ingredient-recognizer.enabled=true", "mealplanner.ingredient-recognizer.api-key=")
                .run(context -> assertThat(context).getFailure().rootCause()
                        .hasMessageContaining("MEALPLANNER_ANTHROPIC_API_KEY"));
    }

    @Test
    void enabledRecognizerUsesConfiguredModel() {
        contextRunner
                .withPropertyValues(
                        "mealplanner.ingredient-recognizer.enabled=true",
                        "mealplanner.ingredient-recognizer.api-key=klucz-testowy")
                .run(context -> assertThat(context.getBean(IngredientRecognizer.class).model())
                        .isEqualTo("claude-opus-5-6"));
    }
}
