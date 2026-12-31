package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FullTextQueryTests {

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "Zupa pomidorowa; zupa | pomidorowa",
            "coś z kurczakiem i ryżem; kurczakiem | ryżem",
            "ŁOSOŚ, 20 minut!; łosoś | 20 | minut",
            "zupa & !(ser):* <-> 'x' \\; zupa | ser | x",
            "coś dla mnie; ''",
            "?!; ''"
    })
    void joinsMeaningfulWords(String query, String expected) {
        assertThat(FullTextQuery.of(query)).isEqualTo(expected);
    }
}
