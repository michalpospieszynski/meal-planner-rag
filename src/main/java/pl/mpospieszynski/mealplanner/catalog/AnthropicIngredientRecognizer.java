package pl.mpospieszynski.mealplanner.catalog;

import com.anthropic.errors.AnthropicException;
import io.micrometer.observation.ObservationRegistry;
import java.util.List;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ContentFilteredException;
import org.springframework.ai.retry.NonTransientAiException;
import pl.mpospieszynski.mealplanner.language.ModelTask;
import tools.jackson.core.JacksonException;

/** Pyta duży model Anthropic. Do dostawcy trafiają tylko nazwy składników. */
class AnthropicIngredientRecognizer implements IngredientRecognizer {

    private static final String INSTRUCTIONS = """
            Porządkujesz listę składników kuchennych. Zdecyduj, czy nowa nazwa oznacza dokładnie ten sam produkt,
            co jeden ze znanych składników. Pomyśl, czy w sklepie kupuje się to samo.

            Ten sam produkt to: inna forma gramatyczna, liczba mnoga, zdrobnienie, synonim, nazwa regionalna albo
            określenie porcji czy kawałka tego samego produktu.
            Inny produkt to: produkt z innego surowca, przetworzony (np. suszony, kiszony, mielony) albo o innych
            alergenach. Podobna nazwa nie wystarcza.

            Odpowiedz w polu verdict:
            - SAME, gdy to ten sam produkt; w polu ingredient podaj dokładną nazwę znanego składnika
            - NEW, gdy to inny produkt; pole ingredient to null
            - UNCERTAIN, gdy masz wątpliwości; w polu ingredient podaj najbliższy znany składnik albo null
            """;

    private final ChatClient chatClient;
    private final String model;

    /** {@code observationRegistry} zlicza czas i tokeny, bo pytania są płatne. */
    AnthropicIngredientRecognizer(AnthropicChatOptions options, ObservationRegistry observationRegistry) {
        this.chatClient = ChatClient.create(AnthropicChatModel.builder()
                .options(options)
                .observationRegistry(observationRegistry)
                .build());
        this.model = options.getModel();
    }

    @Override
    public Answer recognize(String name, List<String> knownIngredients) {
        // Gotowy tekst zamiast szablonu: nazwa może zawierać nawiasy klamrowe.
        String question = "Znane składniki:\n" + String.join("\n", knownIngredients) + "\n\nNowa nazwa:\n" + name;
        Answer answer;
        try {
            answer = chatClient.prompt()
                    .system(INSTRUCTIONS)
                    .messages(ModelTask.INGREDIENT_MERGE.message(question))
                    .call()
                    .entity(Answer.class, spec -> spec.useProviderStructuredOutput());
        } catch (AnthropicException | ContentFilteredException | JacksonException exception) {
            throw new NonTransientAiException("Ingredient recognition failed", exception);
        }
        if (answer == null || answer.verdict() == null) {
            throw new NonTransientAiException("Ingredient recognition returned no verdict");
        }
        return answer;
    }

    @Override
    public String model() {
        return model;
    }
}
