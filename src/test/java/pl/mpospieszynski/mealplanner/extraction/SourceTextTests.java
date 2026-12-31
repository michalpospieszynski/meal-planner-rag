package pl.mpospieszynski.mealplanner.extraction;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SourceTextTests {

    private static final SourceText SOURCE = new SourceText("""
            1 cebula
            2 łyżki oliwy
            1 puszka krojonych pomidorów (400 g)
            Do tego dodaj wędzoną makrelę (około 300 g), a potem łyżkę musztardy i dwie garście rukoli.
            Na bok odłóż: 1 łyżeczka cukru, ocet.
            Na koniec wsyp mąkę i wymieszaj wszystko dokładnie drewnianą łyżką. Podziel na 7 kawałków.
            """);

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            2 łyżki            | oliwa           | true
            1 puszka (400 g)   | pomidory        | true
            1 (około 300 g)    | wędzona makrela | true
            1 łyżka            | musztarda       | true
            2 garście          | rukola          | true
            1 łyżeczka         | cukier          | true
            1 łyżka            | oliwa           | false
            3                  | cebula          | false
            7                  | mąka            | false
            """)
    void findsAmountNearIngredient(String quote, String name, boolean found) {
        assertThat(SOURCE.containsNear(quote, name)).isEqualTo(found);
    }
}
