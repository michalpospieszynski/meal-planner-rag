package pl.mpospieszynski.mealplanner.estimation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import jakarta.validation.Validation;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import pl.mpospieszynski.mealplanner.catalog.PackageEstimate;
import pl.mpospieszynski.mealplanner.catalog.Unit;
import pl.mpospieszynski.mealplanner.language.LanguageModel;
import tools.jackson.databind.json.JsonMapper;

class PackageEstimatorTests {

    @Test
    void readsPackage() {
        assertThat(estimate("{\"sold\": true, \"packageUnit\": \"GRAM\", \"packageAmount\": 300, \"durable\": true}"))
                .isEqualTo(new PackageEstimate("model-testowy", new BigDecimal(300), Unit.GRAM, true));
    }

    /** Opakowanie czegoś, czego supermarket nie ma, nie może trafić na listę zakupów, nawet gdy model je poda. */
    @Test
    void ignoresPackageOfProductThatIsNotSold() {
        assertThat(estimate("{\"sold\": false, \"packageUnit\": \"GRAM\", \"packageAmount\": 20, \"durable\": true}"))
                .isEqualTo(PackageEstimate.notSold("model-testowy"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {
            "nie wiem",
            "{\"sold\": true, \"packageUnit\": \"GRAM\", \"packageAmount\": 0, \"durable\": true}",
            "{\"sold\": true, \"packageUnit\": \"GRAM\", \"packageAmount\": 5001, \"durable\": true}",
            "{\"sold\": true, \"packageUnit\": \"GRAM\", \"durable\": true}",
            "{\"sold\": true, \"packageAmount\": 200, \"durable\": true}",
            "{\"sold\": true, \"packageUnit\": \"LITRE\", \"packageAmount\": 1, \"durable\": true}"})
    void rejectsUnreliableAnswer(String answer) {
        assertThatExceptionOfType(RuntimeException.class).isThrownBy(() -> estimate(answer));
    }

    private static PackageEstimate estimate(String answer) {
        LanguageModel languageModel = mock(LanguageModel.class);
        given(languageModel.model()).willReturn("model-testowy");
        given(languageModel.answer(any(), anyString(), anyString(), anyString())).willReturn(answer);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            return new PackageEstimator(languageModel, JsonMapper.shared(), factory.getValidator())
                    .estimate("pasta tahini");
        }
    }
}
