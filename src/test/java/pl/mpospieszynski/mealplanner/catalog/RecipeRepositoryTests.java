package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.within;

import java.math.BigDecimal;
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
            new NewRecipe("Omlet", "Roztrzep jajka i usmaż.", 10, 1, Set.of(MealType.BREAKFAST),
                    List.of(ingredient("jajko", "3", Unit.PIECE)));

    @Autowired
    private RecipeRepository recipeRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @AfterEach
    void deleteRecipes() {
        jdbcClient.sql("delete from recipe").update();
        jdbcClient.sql("delete from ingredient").update();
    }

    @Test
    void savesRecipeWithEmbeddingAndModelName() {
        Recipe recipe = recipeRepository.save(null, null, OMELETTE, new RecipeEmbedding("test-model", "hash", new float[1024]));

        assertThat(jdbcClient.sql("select model from recipe_embedding where recipe_id = :id")
                        .param("id", recipe.id())
                        .query(String.class)
                        .single())
                .isEqualTo("test-model");
    }

    @Test
    void findsNearestRecipesFirst() {
        Recipe opposite = recipeRepository.save(null, null, OMELETTE, new RecipeEmbedding("test-model", "hash", embedding(-1, 0)));
        Recipe nearest = recipeRepository.save(null, null, OMELETTE, new RecipeEmbedding("test-model", "hash", embedding(1, 0)));
        Recipe middle = recipeRepository.save(null, null, OMELETTE, new RecipeEmbedding("test-model", "hash", embedding(1, 1)));

        List<RecipeMatch> matches = findNearest(10);

        assertThat(matches).extracting(RecipeMatch::recipe).containsExactly(nearest, middle, opposite);
        assertThat(matches.getFirst().score()).isCloseTo(1, within(0.0001));
        assertThat(findNearest(1)).hasSize(1);
    }

    /** Pula ma domyślnie 10 połączeń, więc niezwrócone połączenie blokuje jedenasty odczyt. */
    @Test
    void readingRecipesReturnsConnectionsToPool() {
        Recipe recipe = recipeRepository.save(null, null, OMELETTE, new RecipeEmbedding("test-model", "hash", embedding(1, 0)));

        for (int i = 0; i < 11; i++) {
            assertThat(findNearest(10)).hasSize(1);
            assertThat(recipeRepository.findById(null, recipe.id())).contains(recipe);
        }
    }

    @Test
    void ignoresEmbeddingsFromOtherModels() {
        recipeRepository.save(null, null, OMELETTE, new RecipeEmbedding("other-model", "hash", embedding(1, 0)));

        assertThat(findNearest(10)).isEmpty();
    }

    @Test
    void savesNothingWhenEmbeddingIsInvalid() {
        assertThatExceptionOfType(DataAccessException.class)
                .isThrownBy(() -> recipeRepository.save(null, null, OMELETTE, new RecipeEmbedding("test-model", "hash", new float[3])));

        assertThat(jdbcClient.sql("select count(*) from recipe").query(Integer.class).single()).isZero();
        assertThat(jdbcClient.sql("select count(*) from ingredient").query(Integer.class).single()).isZero();
    }

    @Test
    void newIngredientHasUnknownAllergens() {
        Recipe recipe = recipeRepository.save(null, null, OMELETTE, new RecipeEmbedding("test-model", "hash", embedding(1, 0)));

        assertThat(recipe.ingredients())
                .containsExactly(new RecipeIngredient("jajko", new BigDecimal("3"), Unit.PIECE, null, null));
    }

    @Test
    void reusesKnownIngredientsAndKeepsRecipeOrder() {
        jdbcClient.sql("insert into ingredient (name, allergens) values ('masło', '{MILK}'), ('sól', '{}')").update();
        NewRecipe newRecipe = new NewRecipe("Ziemniaki", "Ugotuj.", 30, 2, Set.of(MealType.LUNCH), List.of(
                ingredient(" Sól ", "2", Unit.GRAM),
                ingredient("MASŁO", "20", Unit.GRAM),
                ingredient("masło", "7.5", Unit.GRAM)));

        Recipe recipe = recipeRepository.save(null, null, newRecipe, new RecipeEmbedding("test-model", "hash", embedding(1, 0)));

        assertThat(recipe.ingredients())
                .containsExactly(
                        new RecipeIngredient("sól", new BigDecimal("2"), Unit.GRAM, Set.of(), null),
                        new RecipeIngredient("masło", new BigDecimal("20"), Unit.GRAM, Set.of(Allergen.MILK), null),
                        new RecipeIngredient("masło", new BigDecimal("7.5"), Unit.GRAM, Set.of(Allergen.MILK), null));
        assertThat(recipeRepository.findById(null, recipe.id())).contains(recipe);
        assertThat(jdbcClient.sql("select count(*) from ingredient").query(Integer.class).single()).isEqualTo(2);
    }

    @Test
    void aliasIsSavedAsItsIngredient() {
        jdbcClient.sql("""
                with egg as (insert into ingredient (name, allergens) values ('jajko', '{EGGS}') returning id)
                insert into ingredient_alias (name, ingredient_id) select 'jajka', id from egg
                """).update();
        NewRecipe newRecipe = new NewRecipe("Omlet", "Usmaż.", 10, 1, Set.of(MealType.BREAKFAST),
                List.of(ingredient("Jajka", "3", Unit.PIECE)));

        Recipe recipe = recipeRepository.save(null, null, newRecipe, new RecipeEmbedding("test-model", "hash", embedding(1, 0)));

        assertThat(recipe.ingredients()).containsExactly(
                new RecipeIngredient("jajko", new BigDecimal("3"), Unit.PIECE, Set.of(Allergen.EGGS), null));
        assertThat(jdbcClient.sql("select count(*) from ingredient").query(Integer.class).single()).isEqualTo(1);
    }

    private static NewRecipeIngredient ingredient(String name, String amount, Unit unit) {
        return new NewRecipeIngredient(name, new BigDecimal(amount), unit);
    }

    private List<RecipeMatch> findNearest(int limit) {
        return recipeRepository.findNearest(
                null, embedding(1, 0), "test-model", RecipeFilter.NONE, new Long[0], limit);
    }

    private static float[] embedding(float first, float second) {
        float[] embedding = new float[1024];
        embedding[0] = first;
        embedding[1] = second;
        return embedding;
    }
}
