package pl.mpospieszynski.mealplanner.interpretation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.retry.NonTransientAiException;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.interpretation.RequestReader.Reading;
import pl.mpospieszynski.mealplanner.language.OllamaLanguageModel;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Sprawdza prawdziwe żądanie i odpowiedź HTTP na lokalnym serwerze, który udaje Ollamę. */
class ModelRequestReaderTests {

    private static final JsonMapper JSON = new JsonMapper();

    private HttpServer server;
    private RequestReader reader;
    private String answer;
    private volatile String requestBody;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/api/chat", exchange -> {
            requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            var response = JSON.createObjectNode().put("model", "gemma4:e4b").put("done", true);
            response.putObject("message").put("role", "assistant").put("content", answer);
            byte[] body = response.toString().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        OllamaChatModel model = OllamaChatModel.builder()
                .ollamaApi(OllamaApi.builder().baseUrl("http://127.0.0.1:" + server.getAddress().getPort()).build())
                .options((OllamaChatOptions) OllamaChatOptions.builder()
                        .model("gemma4:e4b").temperature(0.0).disableThinking().build())
                .build();
        reader = new ModelRequestReader(new OllamaLanguageModel(model), JSON);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void sendsRequestWithSchemaAndReadsAnswer() {
        answer = """
                {"query": "zupa", "days": 3, "people": null, "meals": ["LUNCH"], "maxTimeMinutes": null, "diet": null,
                 "exclusions": ["soi"]}""";

        assertThat(reader.read("Zupy {na} 3 dni, bez soi"))
                .isEqualTo(new Reading("zupa", 3, null, List.of(MealType.LUNCH), null, null, List.of("soi")));

        JsonNode request = JSON.readTree(requestBody);
        assertThat(request.get("model").asString()).isEqualTo("gemma4:e4b");
        assertThat(request.get("think").asBoolean()).isFalse();
        assertThat(request.get("options").get("temperature").asDouble()).isZero();
        assertThat(request.get("format").get("properties").get("people").get("type").toString())
                .isEqualTo("[\"integer\",\"null\"]");
        assertThat(request.get("messages").get(1).get("content").asString()).isEqualTo("Zupy {na} 3 dni, bez soi");
    }

    /** Pusta odpowiedź to np. odmowa. */
    @ParameterizedTest
    @ValueSource(strings = {"{\"query\": \"zu", ""})
    void unusableAnswerIsError(String text) {
        answer = text;

        assertThatExceptionOfType(NonTransientAiException.class).isThrownBy(() -> reader.read("Zupa"));
    }
}
