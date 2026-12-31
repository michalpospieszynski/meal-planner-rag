package pl.mpospieszynski.mealplanner.description;

import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Pyta ten sam lokalny model, który odczytuje prośbę: {@code spring.ai.ollama.chat.model}. */
@Component
class OllamaPlanDescriber implements PlanDescriber {

    private static final String INSTRUCTIONS = """
            Opisz po polsku gotowy plan posiłków. Napisz od 2 do 4 krótkich, naturalnych zdań o tym,
            jak plan zużywa te same produkty w kilku posiłkach. Zwracaj się do użytkownika na "ty".

            Zasady:
            - jedno zdanie mówi o jednym produkcie z listy nietrwałych i o wszystkich daniach podanych przy nim
            - wybierz produkty najciekawsze dla kucharza; gdy lista jest pusta, napisz, jakie dania są w planie
            - pisz tylko o daniach i składnikach podanych niżej, niczego nie dodawaj
            - w text wymieniaj dania po nazwie, bez numerów id i bez żadnych cyfr
            - w recipeIds podaj id wszystkich dań, o których mówi zdanie
            - nie pisz o zdrowiu, kaloriach, dietach, alergiach ani o tym, czego w daniach nie ma
            """;

    private static final String SCHEMA = """
            {
              "type": "object",
              "properties": {
                "sentences": {
                  "type": "array",
                  "minItems": 2,
                  "maxItems": 4,
                  "items": {
                    "type": "object",
                    "properties": {
                      "text": {"type": "string"},
                      "recipeIds": {"type": "array", "minItems": 1, "items": {"type": "integer"}}
                    },
                    "required": ["text", "recipeIds"]
                  }
                }
              },
              "required": ["sentences"]
            }
            """;

    private final ChatClient chatClient;
    private final JsonMapper jsonMapper;

    OllamaPlanDescriber(OllamaChatModel chatModel, JsonMapper jsonMapper) {
        this.chatClient = ChatClient.create(chatModel);
        this.jsonMapper = jsonMapper;
    }

    private record Answer(List<Sentence> sentences) {
    }

    @Override
    public List<Sentence> describe(String facts, List<String> problems) {
        String question = problems.isEmpty()
                ? facts
                : facts + "\nPoprzedni opis był błędny. Napisz nowy i nie powtórz tych błędów:\n- "
                        + String.join("\n- ", problems);
        String answer = chatClient.prompt()
                .system(INSTRUCTIONS)
                .messages(new UserMessage(question))
                .options(OllamaChatOptions.builder().outputSchema(SCHEMA))
                .call()
                .content();
        try {
            Answer description = answer == null ? null : jsonMapper.readValue(answer, Answer.class);
            return description == null || description.sentences() == null ? List.of() : description.sentences();
        } catch (JacksonException exception) {
            // Np. odpowiedź ucięta na limicie tokenów. To nieudana próba, a nie awaria modelu.
            return List.of();
        }
    }
}
