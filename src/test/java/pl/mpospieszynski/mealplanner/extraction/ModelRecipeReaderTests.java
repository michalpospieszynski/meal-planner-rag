package pl.mpospieszynski.mealplanner.extraction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.retry.NonTransientAiException;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Unit;
import pl.mpospieszynski.mealplanner.extraction.RecipeReader.Item;
import pl.mpospieszynski.mealplanner.extraction.RecipeReader.Reading;
import pl.mpospieszynski.mealplanner.language.LanguageModel;
import tools.jackson.databind.json.JsonMapper;

class ModelRecipeReaderTests {

    @Test
    void readsAnswer() {
        assertThat(reader("""
                {"title": "Omlet", "times": ["10 minut"], "servings": null, "mealTypes": ["BREAKFAST"],
                 "ingredients": [{"name": "jajko", "quantity": "2", "estimatedAmount": 2, "estimatedUnit": "PIECE"}], "instructions": "Usmaż.",
                 "estimatedMinutes": 12, "estimatedServings": 1}""").read("Omlet"))
                .isEqualTo(new Reading("Omlet", List.of("10 minut"), null, List.of(MealType.BREAKFAST),
                        List.of(new Item("jajko", "2", BigDecimal.TWO, Unit.PIECE)), "Usmaż.", 12, 1));
    }

    /** Pusta odpowiedź to np. odmowa, a urwana to przekroczony limit tokenów. */
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "{\"title\": \"Om"})
    void unusableAnswerIsError(String answer) {
        assertThatExceptionOfType(NonTransientAiException.class).isThrownBy(() -> reader(answer).read("Omlet"));
    }

    private static RecipeReader reader(String answer) {
        LanguageModel model = mock();
        given(model.answer(any(), anyString(), anyString(), anyString())).willReturn(answer);
        return new ModelRecipeReader(model, new JsonMapper());
    }
}
