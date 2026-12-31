package pl.mpospieszynski.mealplanner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class RecipeTableTests {

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void acceptsRecipeForSeveralMeals() {
        assertThat(insertRecipeWithMealTypes("{BREAKFAST,DINNER}")).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{BRUNCH}", "{BREAKFAST,BRUNCH}", "{NULL}"})
    void rejectsInvalidMealTypes(String mealTypes) {
        assertThatExceptionOfType(DataIntegrityViolationException.class)
                .isThrownBy(() -> insertRecipeWithMealTypes(mealTypes));
    }

    private int insertRecipeWithMealTypes(String mealTypes) {
        return jdbcClient.sql("""
                        insert into recipe (title, instructions, total_time_minutes, servings, meal_types)
                        values ('Omlet', 'Roztrzep jajka i usmaż.', 10, 1, cast(:mealTypes as text[]))
                        """)
                .param("mealTypes", mealTypes)
                .update();
    }
}
