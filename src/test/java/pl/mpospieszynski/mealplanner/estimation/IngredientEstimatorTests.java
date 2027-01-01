package pl.mpospieszynski.mealplanner.estimation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import pl.mpospieszynski.mealplanner.catalog.Allergen;
import pl.mpospieszynski.mealplanner.catalog.FoodGroup;
import pl.mpospieszynski.mealplanner.catalog.IngredientEstimate;
import pl.mpospieszynski.mealplanner.catalog.NewNutrition;
import pl.mpospieszynski.mealplanner.language.LanguageModel;
import tools.jackson.databind.json.JsonMapper;

class IngredientEstimatorTests {

    private static final String TAHINI = """
            {"food": true, "allergens": ["SESAME"], "foodGroups": [], "energyKcal": 595.004, "protein": 17,
             "fat": 53.8, "carbohydrates": 11.9, "fibre": 9.3, "alcohol": 0, "gramsPerMillilitre": 1.0144, "gramsPerPiece": null}
            """;

    @Test
    void readsAndRoundsAnswer() {
        IngredientEstimate estimate = estimate(TAHINI);

        assertThat(estimate.model()).isEqualTo("model-testowy");
        assertThat(estimate.allergens()).containsExactly(Allergen.SESAME);
        assertThat(estimate.foodGroups()).isEmpty();
        assertThat(estimate.gramsPerPiece()).isNull();
        assertThat(estimate.nutrition()).isEqualTo(new NewNutrition(
                "pasta tahini", new BigDecimal("595.00"), new BigDecimal("17.00"), new BigDecimal("53.80"),
                new BigDecimal("11.90"), new BigDecimal("9.30"), new BigDecimal("1.014"), Map.of(), "MODEL", "model-testowy"));
    }

    /** Osoba na diecie bez nabiału nie może dostać dania tylko dlatego, że model wpisał sam alergen, i odwrotnie. */
    @ParameterizedTest
    @CsvSource(delimiter = ';', quoteCharacter = '`', value = {
            "\"MILK\"; ; MILK; DAIRY",
            "; \"CHEESE\"; MILK; DAIRY,CHEESE",
            "\"EGGS\"; ; EGGS; EGGS",
            "; \"FISH\"; FISH; FISH",
            "\"MOLLUSCS\"; \"SEAFOOD\"; MOLLUSCS; SEAFOOD",
            "; \"SEAFOOD\"; CRUSTACEANS,MOLLUSCS; SEAFOOD"})
    void completesAllergenAndGroupOfSameProduct(String allergens, String groups, String allAllergens, String allGroups) {
        IngredientEstimate estimate = estimate(TAHINI
                .replace("[\"SESAME\"]", "[" + (allergens == null ? "" : allergens) + "]")
                .replace("\"foodGroups\": []", "\"foodGroups\": [" + (groups == null ? "" : groups) + "]"));

        assertThat(estimate.allergens()).extracting(Allergen::name).containsExactlyInAnyOrder(allAllergens.split(","));
        assertThat(estimate.foodGroups()).extracting(FoodGroup::name).containsExactlyInAnyOrder(allGroups.split(","));
    }

    @Test
    void alcoholExplainsEnergy() {
        String vodka = """
                {"food": true, "allergens": [], "foodGroups": [], "energyKcal": 231, "protein": 0, "fat": 0,
                 "carbohydrates": 0, "fibre": 0, "alcohol": 33, "gramsPerMillilitre": 0.95, "gramsPerPiece": null}
                """;

        assertThat(estimate(vodka).nutrition().energyKcal()).isEqualByComparingTo("231");
        assertThatExceptionOfType(IllegalStateException.class)
                .isThrownBy(() -> estimate(vodka.replace("\"alcohol\": 33", "\"alcohol\": 0")));
    }

    /** Prawdziwa odpowiedź Haiku dla oregano: suma składników przekracza 100 g. */
    @Test
    void fibreCountedTwiceIsSubtracted() {
        assertThat(estimate("""
                {"food": true, "allergens": [], "foodGroups": [], "energyKcal": 265, "protein": 9, "fat": 4.3,
                 "carbohydrates": 69, "fibre": 42.5, "alcohol": 0, "gramsPerMillilitre": 0.3, "gramsPerPiece": null}
                """).nutrition().carbohydrates()).isEqualByComparingTo("26.5");
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', quoteCharacter = '`', value = {
            "\"food\": true; \"food\": false", "595.004; 59.5", "595.004; 950", "\"protein\": 17; \"protein\": -1",
            "\"protein\": 17; \"protein\": null", "\"carbohydrates\": 11.9; \"carbohydrates\": 60", "[\"SESAME\"]; null",
            "\"gramsPerPiece\": null; \"gramsPerPiece\": 0"})
    void unreliableAnswerIsError(String valid, String invalid) {
        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> estimate(TAHINI.replace(valid, invalid)));
    }

    /** Pusta odpowiedź to np. odmowa, a urwana to przekroczony limit tokenów. */
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "{\"food\": tr"})
    void unusableAnswerIsError(String answer) {
        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> estimate(answer));
    }

    private static IngredientEstimate estimate(String answer) {
        LanguageModel model = mock();
        given(model.answer(any(), anyString(), anyString(), anyString())).willReturn(answer);
        given(model.model()).willReturn("model-testowy");
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            return new IngredientEstimator(model, new JsonMapper(), factory.getValidator()).estimate("pasta tahini");
        }
    }
}
