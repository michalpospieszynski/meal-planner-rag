package pl.mpospieszynski.mealplanner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.catalog.Allergen;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class IngredientTableTests {

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void acceptsEveryAllergenKnownToTheApplication() {
        assertThat(insertWithAllergens(Arrays.toString(Allergen.values()).replace('[', '{').replace(']', '}')))
                .isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{UNKNOWN}", "{MILK,UNKNOWN}", "{NULL}"})
    void rejectsInvalidAllergens(String allergens) {
        assertThatExceptionOfType(DataIntegrityViolationException.class)
                .isThrownBy(() -> insertWithAllergens(allergens));
    }

    private int insertWithAllergens(String allergens) {
        return jdbcClient.sql("insert into ingredient (name, allergens) values ('test', cast(:allergens as text[]))")
                .param("allergens", allergens)
                .update();
    }
}
