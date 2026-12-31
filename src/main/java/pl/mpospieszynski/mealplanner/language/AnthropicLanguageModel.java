package pl.mpospieszynski.mealplanner.language;

import com.anthropic.errors.AnthropicException;
import com.anthropic.models.messages.OutputConfig;
import io.micrometer.observation.ObservationRegistry;
import java.util.List;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.retry.NonTransientAiException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Płatny model Anthropic. Do dostawcy trafia treść prośby, przepisu, planu albo zdjęcie, ale nie dane konta. */
class AnthropicLanguageModel implements LanguageModel {

    private final ChatClient chatClient;
    private final JsonMapper jsonMapper;
    private final String model;

    /** {@code observationRegistry} zlicza czas i tokeny, bo pytania są płatne. */
    AnthropicLanguageModel(AnthropicChatOptions options, JsonMapper jsonMapper, ObservationRegistry observationRegistry) {
        this.chatClient = ChatClient.create(AnthropicChatModel.builder()
                .options(options)
                .observationRegistry(observationRegistry)
                .build());
        this.jsonMapper = jsonMapper;
        this.model = options.getModel();
    }

    @Override
    public String answer(String instructions, String text, String schema) {
        JsonNode supported = jsonMapper.readTree(schema);
        adapt(supported);
        try {
            return chatClient.prompt()
                    .system(instructions)
                    .messages(new UserMessage(text))
                    // Razem ze schematem, bo opcje żądania zastępują całe ustawienie, w którym jest też effort.
                    .options(AnthropicChatOptions.builder()
                            .effort(OutputConfig.Effort.MEDIUM)
                            .outputSchema(supported.toString()))
                    .call()
                    .content();
        } catch (AnthropicException exception) {
            throw new NonTransientAiException("Anthropic model call failed", exception);
        }
    }

    @Override
    public String readImages(String instructions, List<byte[]> jpegs) {
        try {
            return chatClient.prompt().system(instructions).messages(LanguageModel.toMessage(jpegs)).call().content();
        } catch (AnthropicException exception) {
            throw new NonTransientAiException("Anthropic model call failed", exception);
        }
    }

    @Override
    public String model() {
        return model;
    }

    /**
     * API wymaga zamkniętych obiektów, a listy dozwolonych wartości nie łączy z kilkoma typami. Nie przyjmuje też
     * największej liczby elementów listy, więc model dostaje ją jako opis.
     */
    private static void adapt(JsonNode node) {
        if (node instanceof ObjectNode object) {
            if (object.path("type").asString("").equals("object")) {
                object.put("additionalProperties", false);
            }
            if (object.has("maxItems")) {
                int min = object.path("minItems").asInt(0);
                object.put("description", "Od " + min + " do " + object.path("maxItems").asInt() + " elementów.");
                object.put("minItems", Math.min(min, 1));
                object.remove("maxItems");
            }
            if (object.has("enum") && object.path("type").isArray()) {
                object.remove("type");
            }
        }
        node.forEach(AnthropicLanguageModel::adapt);
    }
}
