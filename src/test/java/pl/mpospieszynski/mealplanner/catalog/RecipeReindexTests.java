package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.ResourceAccessException;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;

/** Bez {@code @Transactional}, bo każdy embedding zapisuje się osobno. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class RecipeReindexTests {

    @Autowired
    private RecipeService recipeService;

    @Autowired
    private JdbcClient jdbcClient;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @BeforeEach
    void setUp() {
        given(embeddingModel.embed(anyString())).willReturn(new float[1024]);
    }

    @AfterEach
    void deleteRecipes() {
        jdbcClient.sql("delete from recipe").update();
        jdbcClient.sql("delete from ingredient").update();
    }

    @Test
    void embedsTitleAndInstructions() {
        save("Omlet");

        then(embeddingModel).should().embed("Omlet\nUsmaż.");
    }

    @Test
    void skipsUpToDateRecipes() {
        save("Omlet");
        clearInvocations(embeddingModel);

        assertThat(recipeService.reindex()).isZero();
        then(embeddingModel).should(never()).embed(anyString());
    }

    @Test
    void updatesOnlyRecipesWithChangedText() {
        save("Omlet");
        save("Kanapka");
        jdbcClient.sql("update recipe set instructions = 'Usmaż na maśle.' where title = 'Omlet'").update();
        clearInvocations(embeddingModel);

        assertThat(recipeService.reindex()).isEqualTo(1);
        then(embeddingModel).should().embed("Omlet\nUsmaż na maśle.");
        assertThat(recipeService.reindex()).isZero();
    }

    @Test
    void updatesEmbeddingsWithoutHashOrFromOtherModel() {
        save("Omlet");
        save("Kanapka");
        save("Owsianka");
        jdbcClient.sql("update recipe_embedding set text_hash = null where recipe_id = (select min(id) from recipe)")
                .update();
        jdbcClient.sql("update recipe_embedding set model = 'other' where recipe_id = (select max(id) from recipe)")
                .update();

        assertThat(recipeService.reindex()).isEqualTo(2);
        assertThat(recipeService.reindex()).isZero();
    }

    @Test
    void failedReindexingCanBeResumed() {
        save("Omlet");
        save("Kanapka");
        jdbcClient.sql("update recipe_embedding set text_hash = null").update();
        given(embeddingModel.embed(contains("Kanapka"))).willThrow(new ResourceAccessException("connection refused"));

        assertThatExceptionOfType(ResourceAccessException.class).isThrownBy(recipeService::reindex);

        given(embeddingModel.embed(contains("Kanapka"))).willReturn(new float[1024]);
        assertThat(recipeService.reindex()).isEqualTo(1);
    }

    private void save(String title) {
        recipeService.saveShared(null, new NewRecipe(title, "Usmaż.", 10, 1, Set.of(MealType.BREAKFAST),
                List.of(new NewRecipeIngredient("jajko", BigDecimal.ONE, Unit.PIECE))));
    }
}
