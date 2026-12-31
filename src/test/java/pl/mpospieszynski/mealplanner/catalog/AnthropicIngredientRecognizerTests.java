package pl.mpospieszynski.mealplanner.catalog;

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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.retry.NonTransientAiException;
import pl.mpospieszynski.mealplanner.catalog.IngredientRecognizer.Answer;
import pl.mpospieszynski.mealplanner.catalog.IngredientRecognizer.Verdict;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Sprawdza prawdziwe żądanie i odpowiedź HTTP na lokalnym serwerze, który udaje API Anthropic. */
class AnthropicIngredientRecognizerTests {

    private static final JsonMapper JSON = new JsonMapper();

    private HttpServer server;
    private IngredientRecognizer recognizer;
    private int status = 200;
    private String responseBody;
    private volatile String requestBody;
    private volatile String requestKey;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/v1/messages", exchange -> {
            requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            requestKey = exchange.getRequestHeaders().getFirst("Authorization");
            byte[] body = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        recognizer = new AnthropicIngredientRecognizer(AnthropicChatOptions.builder()
                .model("claude-opus-5-6")
                .apiKey("klucz-testowy")
                .baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
                .maxRetries(0)
                .build(), ObservationRegistry.NOOP);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void sendsNamesAndSchemaAndReadsAnswer() {
        modelAnswers("end_turn", "{\"verdict\": \"SAME\", \"ingredient\": \"jajko\"}");

        assertThat(recognizer.recognize("jajka {duże}", List.of("jajko", "mleko")))
                .isEqualTo(new Answer(Verdict.SAME, "jajko"));

        JsonNode request = JSON.readTree(requestBody);
        assertThat(requestKey).isEqualTo("Bearer klucz-testowy");
        assertThat(request.path("model").asString()).isEqualTo("claude-opus-5-6");
        assertThat(request.path("messages").toString()).contains("jajko\\nmleko", "jajka {duże}");
        JsonNode format = request.path("output_config").path("format");
        assertThat(format.path("type").asString()).isEqualTo("json_schema");
        assertThat(format.path("schema").toString()).contains("SAME", "NEW", "UNCERTAIN");
        assertThat(request.has("temperature")).isFalse();
    }

    @Test
    void readsAnswerWithoutIngredient() {
        modelAnswers("end_turn", "{\"verdict\": \"NEW\", \"ingredient\": null}");

        assertThat(recognizer.recognize("tofu", List.of("jajko"))).isEqualTo(new Answer(Verdict.NEW, null));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "refusal                   | ''",
            "max_tokens                | {\"verdict\": \"SAME\", \"ingr",
            "schema_enforcement_failed | nie wiem",
            "end_turn                  | {\"verdict\": \"INNE\", \"ingredient\": null}",
            "end_turn                  | {}"})
    void unusableAnswerIsReportedAsModelFailure(String stopReason, String text) {
        modelAnswers(stopReason, text);

        assertThatExceptionOfType(NonTransientAiException.class)
                .isThrownBy(() -> recognizer.recognize("jajka", List.of("jajko")));
    }

    @ParameterizedTest
    @CsvSource({"401, authentication_error", "429, rate_limit_error", "529, overloaded_error"})
    void apiErrorIsReportedAsModelFailure(int errorStatus, String type) {
        status = errorStatus;
        responseBody = "{\"type\": \"error\", \"error\": {\"type\": \"" + type + "\", \"message\": \"x\"}}";

        assertThatExceptionOfType(NonTransientAiException.class)
                .isThrownBy(() -> recognizer.recognize("jajka", List.of("jajko")));
    }

    @Test
    void connectionFailureIsReportedAsModelFailure() {
        server.stop(0);

        assertThatExceptionOfType(NonTransientAiException.class)
                .isThrownBy(() -> recognizer.recognize("jajka", List.of("jajko")));
    }

    private void modelAnswers(String stopReason, String text) {
        responseBody = """
                {"id": "msg_1", "type": "message", "role": "assistant", "model": "claude-opus-5-6",
                 "content": [{"type": "text", "text": %s}], "stop_reason": "%s", "stop_sequence": null,
                 "usage": {"input_tokens": 1, "output_tokens": 1}}
                """.formatted(JSON.writeValueAsString(text), stopReason);
    }
}
