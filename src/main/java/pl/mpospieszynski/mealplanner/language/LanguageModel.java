package pl.mpospieszynski.mealplanner.language;

import java.util.List;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.content.Media;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.util.MimeTypeUtils;

/** Model językowy, który odczytuje prośby i przepisy oraz opisuje plany. Wybiera go {@code mealplanner.language-model.provider}. */
public interface LanguageModel {

    /**
     * {@code schema} to JSON Schema odpowiedzi. Wynik i tak trzeba sprawdzić: może być pusty, np. po odmowie, albo ucięty.
     *
     * @throws RuntimeException gdy model nie odpowiada; API zamienia ją na odpowiedź 503
     */
    String answer(String instructions, String text, String schema);

    /**
     * Odpowiada zwykłym tekstem na podstawie zdjęć JPEG. Wynik też może być pusty albo ucięty.
     *
     * @throws RuntimeException jak w {@link #answer}
     */
    String readImages(String instructions, List<byte[]> jpegs);

    /** Nazwa modelu, zapisywana przy danych, które od niego pochodzą. */
    String model();

    /** Instrukcje są osobno, a same obrazy bez żadnego tekstu nie są dozwolone. */
    static UserMessage toMessage(List<byte[]> jpegs) {
        return UserMessage.builder()
                .text("Obrazy:")
                .media(jpegs.stream().map(jpeg -> new Media(MimeTypeUtils.IMAGE_JPEG, new ByteArrayResource(jpeg))).toList())
                .build();
    }
}
