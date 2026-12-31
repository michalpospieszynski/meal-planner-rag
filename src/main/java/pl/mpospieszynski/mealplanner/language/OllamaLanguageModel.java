package pl.mpospieszynski.mealplanner.language;

import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaChatOptions;

/** Lokalny model, więc treść nie opuszcza komputera. Wskazuje go {@code spring.ai.ollama.chat.model}. */
public class OllamaLanguageModel implements LanguageModel {

    private final ChatClient chatClient;
    private final String model;

    public OllamaLanguageModel(OllamaChatModel chatModel) {
        this.chatClient = ChatClient.create(chatModel);
        this.model = chatModel.getOptions().getModel();
    }

    @Override
    public String answer(String instructions, String text, String schema) {
        // Gotowa wiadomość zamiast szablonu: tekst może zawierać nawiasy klamrowe.
        return chatClient.prompt()
                .system(instructions)
                .messages(new UserMessage(text))
                .options(OllamaChatOptions.builder().outputSchema(schema))
                .call()
                .content();
    }

    @Override
    public String readImages(String instructions, List<byte[]> jpegs) {
        return chatClient.prompt().system(instructions).messages(LanguageModel.toMessage(jpegs)).call().content();
    }

    @Override
    public String model() {
        return model;
    }
}
