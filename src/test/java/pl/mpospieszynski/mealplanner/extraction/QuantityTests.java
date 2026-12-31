package pl.mpospieszynski.mealplanner.extraction;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import pl.mpospieszynski.mealplanner.catalog.Unit;

class QuantityTests {

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            400 g                | 400   | GRAM
            25 dag               | 250   | GRAM
            1,5 kg               | 1500  | GRAM
            1 l                  | 1000  | MILLILITRE
            ok. 900 ml           | 900   | MILLILITRE
            1 puszka (400 g)     | 400   | GRAM
            dwie puszki po 400 g | 800   | GRAM
            2 x 15 g             | 30    | GRAM
            2x125g               | 250   | GRAM
            2 opakowania (2 x 15 g) | 30 | GRAM
            4 szt.               | 4     | PIECE
            1/2                  | 0.5   | PIECE
            dwie                 | 2     | PIECE
            2 cebule             | 2     | PIECE
            """)
    void readsGivenAmount(String text, BigDecimal amount, Unit unit) {
        assertThat(Quantity.read(text, "cebula")).contains(new Quantity(amount, unit, false));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            2 łyżki               | 30    | MILLILITRE
            łyżeczka              | 5     | MILLILITRE
            1 i 1/2 szklanki      | 375   | MILLILITRE
            ¾ szklanki            | 187.5 | MILLILITRE
            pół szklanki          | 125   | MILLILITRE
            1/2 szklanki 18%      | 125   | MILLILITRE
            szczypta              | 1     | GRAM
            3 ząbki               | 12    | GRAM
            """)
    void convertsHouseholdMeasure(String text, BigDecimal amount, Unit unit) {
        assertThat(Quantity.read(text, "śmietanka")).contains(new Quantity(amount, unit, true));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            4-6              | 5    | PIECE
            2 lub 3          | 3    | PIECE
            1/2 - 1          | 0.75 | PIECE
            1-2 łyżki        | 22.5 | MILLILITRE
            200–300 g        | 250  | GRAM
            od 1 do 1,5 kg   | 1250 | GRAM
            """)
    void takesMiddleOfRange(String text, BigDecimal amount, Unit unit) {
        assertThat(Quantity.read(text, "cebula")).contains(new Quantity(amount, unit, true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "garść", "1 pęczek", "puszka", "do smaku", "1-10 łyżek", "3-2", "1 albo 200 g", "2 puszki (400 g)", "3 opakowania (2 x 15 g)", "0 g", "1/0 kg", "9999999 kg"})
    void doesNotGuess(String text) {
        assertThat(Quantity.read(text, "miód")).isEmpty();
    }
}
