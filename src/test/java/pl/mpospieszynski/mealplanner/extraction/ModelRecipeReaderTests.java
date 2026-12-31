package pl.mpospieszynski.mealplanner.extraction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.retry.NonTransientAiException;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.extraction.RecipeReader.Item;
import pl.mpospieszynski.mealplanner.extraction.RecipeReader.Reading;
import tools.jackson.databind.json.JsonMapper;

class ModelRecipeReaderTests {

    @Test
    void readsAnswer() {
        assertThat(reader("""
                {"title": "Omlet", "times": ["10 minut"], "servings": null, "mealTypes": ["BREAKFAST"],
                 "ingredients": [{"name": "jajko", "quantity": "2"}], "instructions": "Usmaż."}""").read("Omlet"))
                .isEqualTo(new Reading("Omlet", List.of("10 minut"), null, List.of(MealType.BREAKFAST),
                        List.of(new Item("jajko", "2")), "Usmaż."));
    }

    /** Pusta odpowiedź to np. odmowa, a urwana to przekroczony limit tokenów. */
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "{\"title\": \"Om"})
    void unusableAnswerIsError(String answer) {
        assertThatExceptionOfType(NonTransientAiException.class).isThrownBy(() -> reader(answer).read("Omlet"));
    }

    private static RecipeReader reader(String answer) {
        return new ModelRecipeReader((instructions, text, schema) -> answer, new JsonMapper());
    }
}
