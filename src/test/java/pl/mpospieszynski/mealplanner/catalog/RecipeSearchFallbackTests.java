package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.decision.DecisionPrompt;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.ResourceAccessException;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;

/** Awaria modelu pogarsza wynik, ale nie blokuje odpowiedzi. Reranker nie działa w żadnym teście. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles("rerank")
@Transactional
class RecipeSearchFallbackTests {

    private static final RecipeFilter DINNER = filter(MealType.DINNER, Set.of());

    @Autowired
    private RecipeService recipeService;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @MockitoBean
    private DecisionModel decisionModel;

    @BeforeEach
    void setUp() {
        given(embeddingModel.embed(anyString())).willReturn(vector(1));
        save("Placki", "mąka");
        save("Zupa z dyni", "dynia");
        save("Pieczony kurczak", "kurczak");
        given(decisionModel.call(any(DecisionPrompt.class))).willThrow(new ResourceAccessException("connection refused"));
    }

    @Test
    void keepsSearchOrderWithoutReranker() {
        assertThat(titles(recipeService.search(null, "dynia", DINNER, 2))).containsExactly("Placki", "Zupa z dyni");
    }

    /** Przepisy bez słów z prośby są na końcu. Bez nich plan mógłby nie powstać. */
    @Test
    void searchesByWordsWithoutEmbedding() {
        embeddingFails();

        assertThat(titles(recipeService.search(null, "coś z dynią", DINNER, 10)))
                .containsExactly("Zupa z dyni", "Placki", "Pieczony kurczak");
        assertThat(recipeService.search(null, "z", DINNER, 10)).hasSize(3);
    }

    @Test
    void keepsHardConstraintsWithoutEmbedding() {
        embeddingFails();

        assertThat(titles(recipeService.search(null, "kurczak", filter(MealType.DINNER, Set.of("kurczak")), 10)))
                .containsExactly("Placki", "Zupa z dyni");
        assertThat(recipeService.search(null, "kurczak", filter(MealType.LUNCH, Set.of()), 10)).isEmpty();
    }

    /** Przy kilku posiłkach użytkownik czeka na niedziałający model najwyżej raz. */
    @Test
    void asksFailedModelsOnce() {
        recipeService.search(null, "obiad", List.of(DINNER, DINNER, DINNER), 10);
        then(decisionModel).should(times(1)).call(any(DecisionPrompt.class));

        clearInvocations(embeddingModel);
        embeddingFails();
        recipeService.search(null, "obiad", List.of(DINNER, DINNER, DINNER), 10);
        then(embeddingModel).should(times(1)).embed("obiad");
    }

    @Test
    void doesNotWaitForSilentModel() {
        CountDownLatch never = new CountDownLatch(1);

        assertThat(ModelCall.within(Duration.ofMillis(50), "test", () -> {
            never.await();
            return "odpowiedź";
        })).isEmpty();
        assertThat(ModelCall.within(Duration.ofSeconds(5), "test", () -> "odpowiedź")).contains("odpowiedź");
    }

    private void embeddingFails() {
        given(embeddingModel.embed(anyString())).willThrow(new ResourceAccessException("connection refused"));
    }

    private void save(String title, String ingredient) {
        recipeService.saveShared(null, new NewRecipe(title, "Przygotuj.", 10, 1, Set.of(MealType.DINNER),
                List.of(new NewRecipeIngredient(ingredient, BigDecimal.ONE, Unit.GRAM))));
    }

    private static RecipeFilter filter(MealType meal, Set<String> withoutIngredients) {
        return new RecipeFilter(null, withoutIngredients, null, meal, null, null, false);
    }

    private static List<String> titles(List<RecipeMatch> matches) {
        return matches.stream().map(match -> match.recipe().title()).toList();
    }

    private static float[] vector(float first) {
        float[] vector = new float[1024];
        vector[0] = first;
        return vector;
    }
}
