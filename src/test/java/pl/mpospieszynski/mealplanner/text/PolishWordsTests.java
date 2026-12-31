package pl.mpospieszynski.mealplanner.text;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PolishWordsTests {

    @ParameterizedTest
    @CsvSource({
            "koperek, koperku", "cukinia, cukinii", "pieczarki, pieczarek", "jajko, jajek", "ogórek, ogórków",
            "jajko, jaja", "kurczak, kurczakiem", "dynia, dynią", "ryż, ryżem", "twaróg, twarogu", "łosoś, łososia", "czosnek, czosnku",
            "mąka, mąki", "mąkę, mące", "mak, maku", "sezam, sezamu", "orzechy ziemne, orzechów ziemnych", "Śmietana, smietany"})
    void joinsFormsOfSameWord(String first, String second) {
        assertThat(PolishWords.stems(first)).isEqualTo(PolishWords.stems(second));
    }

    @ParameterizedTest
    @CsvSource({
            "ser, seler", "kakao, kaki", "pestki, pesto", "orzechy, orzechowe", "soja, soczewica", "kolendra, koperek",
            "mąka, mak", "mąki, makiem", "kumin, kurkuma", "kasza, kapusta", "ziemne, ziemniaki"})
    void keepsDifferentWordsApart(String first, String second) {
        assertThat(PolishWords.stems(first)).isNotEqualTo(PolishWords.stems(second));
    }
}
