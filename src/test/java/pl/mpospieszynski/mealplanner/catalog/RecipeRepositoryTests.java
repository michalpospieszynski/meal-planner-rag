package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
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
    void findsNearestRecipesFirst() {
        Recipe opposite = recipeRepository.save(OMELETTE, embedding(-1, 0), "test-model");
        Recipe nearest = recipeRepository.save(OMELETTE, embedding(1, 0), "test-model");
        Recipe middle = recipeRepository.save(OMELETTE, embedding(1, 1), "test-model");

        List<RecipeMatch> matches = recipeRepository.findNearest(embedding(1, 0), "test-model", 10);

        assertThat(matches).extracting(RecipeMatch::recipe).containsExactly(nearest, middle, opposite);
        assertThat(matches.getFirst().similarity()).isCloseTo(1, within(0.0001));
        assertThat(recipeRepository.findNearest(embedding(1, 0), "test-model", 1)).hasSize(1);
    }

    @Test
    void ignoresEmbeddingsFromOtherModels() {
        recipeRepository.save(OMELETTE, embedding(1, 0), "other-model");

        assertThat(recipeRepository.findNearest(embedding(1, 0), "test-model", 10)).isEmpty();
    }

    @Test
    void savesNothingWhenEmbeddingIsInvalid() {
        assertThatExceptionOfType(DataAccessException.class)
                .isThrownBy(() -> recipeRepository.save(OMELETTE, new float[3], "test-model"));

        assertThat(jdbcClient.sql("select count(*) from recipe").query(Integer.class).single()).isZero();
    }

    private static float[] embedding(float first, float second) {
        float[] embedding = new float[1024];
        embedding[0] = first;
        embedding[1] = second;
        return embedding;
    }
}
