package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.clearInvocations;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;

/** Porównywane warianty embeddingów: profile {@code qwen} i {@code ingredients}. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles({"qwen", "ingredients"})
class RecipeEmbeddingVariantTests {

    @Autowired
    private RecipeService recipeService;

    @Autowired
    private JdbcClient jdbcClient;

    @Value("${spring.ai.ollama.embedding.model}")
    private String model;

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
    void embedsIngredientsInRecipeOrder() {
        save();

        then(embeddingModel).should().embed("Omlet\nSkładniki: mleko, jajko\nUsmaż.");
        assertThat(recipeService.reindex()).isZero();
    }

    @Test
    void reindexesRecipesEmbeddedWithoutIngredients() {
        save();
        jdbcClient.sql("update recipe_embedding set text_hash = :hash")
                .param("hash", RecipeText.of("Omlet", "Usmaż.").hash())
                .update();
        clearInvocations(embeddingModel);

        assertThat(recipeService.reindex()).isEqualTo(1);
        then(embeddingModel).should().embed("Omlet\nSkładniki: mleko, jajko\nUsmaż.");
    }

    @Test
    void addsInstructionOnlyToQuery() {
        recipeService.search(null, "omlet", RecipeFilter.NONE);

        assertThat(model).isEqualTo("qwen3-embedding:0.6b");
        then(embeddingModel).should().embed(
                "Instruct: Given a request for a meal, retrieve recipes that match the request\nQuery:omlet");
    }

    private void save() {
        recipeService.saveShared(null, new NewRecipe("Omlet", "Usmaż.", 10, 1, Set.of(MealType.BREAKFAST), List.of(
                new NewRecipeIngredient(" Mleko", BigDecimal.ONE, Unit.MILLILITRE),
                new NewRecipeIngredient("jajko", BigDecimal.ONE, Unit.PIECE))));
    }
}
