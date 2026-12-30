package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;

/** Bez {@code @Transactional}, bo sprawdza transakcję samego repozytorium. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class RecipeRepositoryTests {

    private static final NewRecipe OMELETTE =
            new NewRecipe("Omlet", "Roztrzep jajka i usmaż.", 10, 1, Set.of(MealType.BREAKFAST));

    @Autowired
    private RecipeRepository recipeRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @AfterEach
    void deleteRecipes() {
        jdbcClient.sql("delete from recipe").update();
    }

    @Test
    void savesRecipeWithEmbeddingAndModelName() {
        Recipe recipe = recipeRepository.save(OMELETTE, new float[1024], "test-model");

        assertThat(jdbcClient.sql("select model from recipe_embedding where recipe_id = :id")
                        .param("id", recipe.id())
                        .query(String.class)
                        .single())
                .isEqualTo("test-model");
    }

    @Test
    void savesNothingWhenEmbeddingIsInvalid() {
        assertThatExceptionOfType(DataAccessException.class)
                .isThrownBy(() -> recipeRepository.save(OMELETTE, new float[3], "test-model"));

        assertThat(jdbcClient.sql("select count(*) from recipe").query(Integer.class).single()).isZero();
    }
}
