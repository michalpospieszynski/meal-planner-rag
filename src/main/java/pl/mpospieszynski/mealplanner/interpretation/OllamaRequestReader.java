package pl.mpospieszynski.mealplanner.interpretation;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Pyta lokalny model. Prośba nie opuszcza komputera. Model wskazuje {@code spring.ai.ollama.chat.model}. */
@Component
class OllamaRequestReader implements RequestReader {

    private static final String INSTRUCTIONS = """
            Odczytaj prośbę o plan posiłków i zapisz ją w polach. Nie zgaduj: zapisz tylko to, co wynika z prośby.

            - query: krótko, na jakie dania użytkownik ma ochotę, bez liczby dni, osób i bez wykluczeń;
              pusty tekst, gdy nie podał
            - days: liczba dni; dziś, jutro albo jeden konkretny dzień to 1, weekend to 2, tydzień to 7; null, gdy nie podał
            - people: liczba osób, razem z piszącym, jeśli też będzie jadł; null, gdy nie podał
            - meals: BREAKFAST to śniadanie, LUNCH to obiad, DINNER to kolacja; pusta lista, gdy nie wskazał posiłków
            - maxTimeMinutes: najdłuższy czas przygotowania w minutach, tylko gdy podał konkretny czas;
              w przeciwnym razie null
            - diet: VEGETARIAN lub VEGAN, w przeciwnym razie null
            - exclusions: wszystko, czego ktoś nie może lub nie chce jeść, także alergie, nietolerancje i choroby.
              Każda rzecz osobno, przepisana dokładnie słowami z prośby, bez zamiany na inną nazwę.
              Przykład: "uczulenie na kiwi, bez pora" to ["kiwi", "pora"]
            """;

    /** Własny schemat, bo wygenerowany z klasy wymaga wartości, więc model musiałby zgadywać. */
    private static final String SCHEMA = """
            {
              "type": "object",
              "properties": {
                "query": {"type": "string"},
                "days": {"type": ["integer", "null"]},
                "people": {"type": ["integer", "null"]},
                "meals": {"type": "array", "items": {"type": "string", "enum": ["BREAKFAST", "LUNCH", "DINNER"]}},
                "maxTimeMinutes": {"type": ["integer", "null"]},
                "diet": {"type": ["string", "null"], "enum": ["VEGETARIAN", "VEGAN", null]},
                "exclusions": {"type": "array", "items": {"type": "string"}}
              },
              "required": ["query", "days", "people", "meals", "maxTimeMinutes", "diet", "exclusions"]
            }
            """;

    private final ChatClient chatClient;
    private final JsonMapper jsonMapper;

    OllamaRequestReader(OllamaChatModel chatModel, JsonMapper jsonMapper) {
        this.chatClient = ChatClient.create(chatModel);
        this.jsonMapper = jsonMapper;
    }

    @Override
    public Reading read(String text) {
        // Gotowa wiadomość zamiast szablonu: prośba może zawierać nawiasy klamrowe.
        String answer = chatClient.prompt()
                .system(INSTRUCTIONS)
                .messages(new UserMessage(text))
                .options(OllamaChatOptions.builder().outputSchema(SCHEMA))
                .call()
                .content();
        try {
            Reading reading = answer == null ? null : jsonMapper.readValue(answer, Reading.class);
            if (reading == null) {
                throw new NonTransientAiException("Request reading returned no answer");
            }
            return reading;
        } catch (JacksonException exception) {
            throw new NonTransientAiException("Request reading returned an invalid answer", exception);
        }
    }
}
