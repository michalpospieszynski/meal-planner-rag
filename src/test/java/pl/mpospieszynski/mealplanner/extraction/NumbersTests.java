package pl.mpospieszynski.mealplanner.extraction;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NumbersTests {

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            30 minut            | 30
            1 godz. 10 min      | 70
            1,5 h               | 90
            półtorej godziny    | 90
            godzina             | 60
            30-40 minut         |
            krótko              |
            """)
    void readsMinutes(String text, Integer minutes) {
        assertThat(Numbers.readMinutes(text)).isEqualTo(minutes);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            4 porcje            | 4
            dla sześciu osób    | 6
            4-6 osób            |
            0 porcji            |
            dla rodziny         |
            """)
    void readsServings(String text, Integer servings) {
        assertThat(Numbers.readServings(text)).isEqualTo(servings);
    }
}
