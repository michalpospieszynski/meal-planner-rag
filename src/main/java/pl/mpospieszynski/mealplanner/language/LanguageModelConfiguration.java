package pl.mpospieszynski.mealplanner.language;

import io.micrometer.observation.ObservationRegistry;
import java.time.Duration;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.Assert;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
class LanguageModelConfiguration {

    // Podany wprost, bo inaczej biblioteka użyłaby zmiennej ANTHROPIC_BASE_URL, ustawianej też dla innych narzędzi.
    private static final String BASE_URL = "https://api.anthropic.com";

    @Bean
    @ConditionalOnProperty(name = "mealplanner.language-model.provider", havingValue = "ollama")
    LanguageModel ollamaLanguageModel(OllamaChatModel chatModel) {
        return new OllamaLanguageModel(chatModel);
    }

    @Bean
    @ConditionalOnProperty(name = "mealplanner.language-model.provider", havingValue = "anthropic")
    LanguageModel anthropicLanguageModel(
            @Value("${mealplanner.language-model.anthropic-model}") String model,
            @Value("${mealplanner.language-model.api-key}") String apiKey,
            JsonMapper jsonMapper,
            ObservationRegistry observationRegistry) {
        Assert.hasText(apiKey, "Set MEALPLANNER_ANTHROPIC_API_KEY to use the Anthropic language model");
        return new AnthropicLanguageModel(
                AnthropicChatOptions.builder()
                        .model(model)
                        .apiKey(apiKey)
                        .baseUrl(BASE_URL)
                        // Krótkie rozumowanie przed odpowiedzią. Bez niego 12 z 26 opisów nie przeszło kontroli.
                        .thinkingAdaptive()
                        // Obejmuje też rozumowanie. Długi przepis z szacunkami przy każdym składniku nie może się urwać.
                        .maxTokens(8000)
                        // Użytkownik czeka na odpowiedź, a domyślny limit to 10 minut.
                        .timeout(Duration.ofSeconds(30))
                        .build(),
                jsonMapper, observationRegistry);
    }
}
