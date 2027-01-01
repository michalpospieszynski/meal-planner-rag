package pl.mpospieszynski.mealplanner.language;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.sun.net.httpserver.HttpServer;
import io.micrometer.observation.ObservationRegistry;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.observation.ChatModelObservationContext;
import org.springframework.ai.retry.NonTransientAiException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Sprawdza prawdziwe żądanie i odpowiedź HTTP na lokalnym serwerze, który udaje API Anthropic. */
class AnthropicLanguageModelTests {

    private static final JsonMapper JSON = new JsonMapper();

    private static final String SCHEMA = """
            {
              "type": "object",
              "properties": {
                "diet": {"type": ["string", "null"], "enum": ["VEGAN", null]},
                "sentences": {
                  "type": "array", "minItems": 2, "maxItems": 4,
                  "items": {"type": "object", "properties": {"text": {"type": "string"}}, "required": ["text"]}
                }
              },
              "required": ["diet", "sentences"]
            }
            """;

    private HttpServer server;
    private LanguageModel model;
    private int status = 200;
    private String responseBody;
    private volatile String requestBody;
    private ChatModelObservationContext call;

    @BeforeEach
    void startServer() throws IOException {
        ObservationRegistry observations = ObservationRegistry.create();
        observations.observationConfig().observationHandler(context -> {
            if (context instanceof ChatModelObservationContext modelCall) {
                call = modelCall;
            }
            return false;
        });
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/v1/messages", exchange -> {
            requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] body = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        model = new AnthropicLanguageModel(AnthropicChatOptions.builder()
                .model("claude-haiku-5-5")
                .apiKey("klucz-testowy")
                .baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
                .maxRetries(0)
                .build(), JSON, observations);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void sendsSchemaInFormAcceptedByApi() {
        modelAnswers("end_turn", "{\"diet\": null, \"sentences\": []}");

        assertThat(model.answer(ModelTask.RECIPE, "Odczytaj", "Zupy {na} 3 dni", SCHEMA)).isEqualTo("{\"diet\": null, \"sentences\": []}");

        JsonNode request = JSON.readTree(requestBody);
        assertThat(request.path("model").asString()).isEqualTo("claude-haiku-5-5");
        assertThat(request.path("messages").toString()).contains("Zupy {na} 3 dni");
        // Schemat i effort są w jednym ustawieniu, więc jedno łatwo nadpisuje drugie.
        assertThat(request.path("output_config").has("effort")).isTrue();
        JsonNode schema = request.path("output_config").path("format").path("schema");
        assertThat(schema.path("additionalProperties").toString()).isEqualTo("false");
        assertThat(schema.path("properties").path("diet").toString()).isEqualTo("{\"enum\":[\"VEGAN\",null]}");
        JsonNode sentences = schema.path("properties").path("sentences");
        assertThat(sentences.path("description").asString()).isEqualTo("Od 2 do 4 elementów.");
        assertThat(sentences.path("minItems").asInt()).isEqualTo(1);
        assertThat(sentences.has("maxItems")).isFalse();
        assertThat(sentences.path("items").path("additionalProperties").toString()).isEqualTo("false");
    }

    @Test
    void sendsImages() {
        modelAnswers("end_turn", "Omlet");

        assertThat(model.readImages("Przepisz", List.of(new byte[] {1, 2, 3}, new byte[] {4}))).isEqualTo("Omlet");

        JsonNode request = JSON.readTree(requestBody);
        assertThat(request.path("system").toString()).contains("Przepisz");
        assertThat(request.findValues("source")).extracting(JsonNode::toString)
                .satisfiesExactly(
                        image -> assertThat(image).contains("base64", "image/jpeg", "AQID"),
                        image -> assertThat(image).contains("BA=="));
    }

    /** Na tym polega zapis kosztów: cel, tokeny i błąd muszą być w obserwacji, a celu nie może być w żądaniu. */
    @Test
    void observationTellsTaskAndTokens() {
        modelAnswers("end_turn", "{}");

        model.answer(ModelTask.RECIPE, "Odczytaj", "Zupa", SCHEMA);

        assertThat(ModelTask.of(call.getRequest())).isEqualTo(ModelTask.RECIPE);
        assertThat(call.getRequest().getOptions().getModel()).isEqualTo("claude-haiku-5-5");
        assertThat(call.getResponse().getMetadata().getUsage().getPromptTokens()).isEqualTo(1);
        assertThat(requestBody).doesNotContain("modelTask", "RECIPE");

        model.readImages("Przepisz", List.of(new byte[] {1}));

        assertThat(ModelTask.of(call.getRequest())).isEqualTo(ModelTask.IMAGE);
    }

    @Test
    void refusalIsEmptyAnswer() {
        modelAnswers("refusal", "");

        assertThat(model.answer(ModelTask.RECIPE, "Odczytaj", "Zupa", SCHEMA)).isEmpty();
    }

    @Test
    void apiErrorIsReportedAsModelFailure() {
        status = 529;
        responseBody = "{\"type\": \"error\", \"error\": {\"type\": \"overloaded_error\", \"message\": \"x\"}}";

        assertThatExceptionOfType(NonTransientAiException.class)
                .isThrownBy(() -> model.answer(ModelTask.RECIPE, "Odczytaj", "Zupa", SCHEMA));
    }

    private void modelAnswers(String stopReason, String text) {
        responseBody = """
                {"id": "msg_1", "type": "message", "role": "assistant", "model": "claude-haiku-5-5",
                 "content": [{"type": "text", "text": %s}], "stop_reason": "%s", "stop_sequence": null,
                 "usage": {"input_tokens": 1, "output_tokens": 1}}
                """.formatted(JSON.writeValueAsString(text), stopReason);
    }
}
