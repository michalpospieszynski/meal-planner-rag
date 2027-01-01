package pl.mpospieszynski.mealplanner.language;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;

/** Po co pytamy model językowy. Dzięki temu widać, która część aplikacji ile kosztuje i jak często zawodzi. */
public enum ModelTask {
    PLAN_REQUEST,
    PLAN_DESCRIPTION,
    RECIPE,
    IMAGE,
    INGREDIENT_ESTIMATE,
    INGREDIENT_PACKAGE,
    INGREDIENT_MERGE;

    private static final String KEY = "modelTask";

    /** Cel jedzie razem z wiadomością, ale zostaje w aplikacji. Dostawca go nie dostaje. */
    public UserMessage message(String text, Media... media) {
        return UserMessage.builder().text(text).media(List.of(media)).metadata(Map.of(KEY, this)).build();
    }

    /** {@code null}, gdy to pytanie nie ma celu, np. z rerankera. */
    public static ModelTask of(Prompt prompt) {
        return prompt.getInstructions().stream()
                .map(message -> message.getMetadata().get(KEY) instanceof ModelTask task ? task : null)
                .filter(Objects::nonNull)
                .findFirst().orElse(null);
    }
}
