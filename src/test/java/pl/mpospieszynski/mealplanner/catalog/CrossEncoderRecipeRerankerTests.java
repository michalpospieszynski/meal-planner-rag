package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class CrossEncoderRecipeRerankerTests {

    private final RestClient.Builder builder = RestClient.builder().baseUrl("http://reranker");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final RecipeReranker reranker = new CrossEncoderRecipeReranker(builder);

    @Test
    void matchesScoresToRecipesByIndex() {
        server.expect(requestTo("http://reranker/rerank"))
                .andExpect(jsonPath("$.query").value("obiad z rybą"))
                .andExpect(jsonPath("$.raw_scores").value(true))
                .andExpect(jsonPath("$.texts.length()").value(3))
                .andExpect(jsonPath("$.texts[0]").value("Zupa\nPosiłki: obiad, kolacja\nCzas: 25 min\nSkładniki: dorsz\nUpiecz."))
                .andRespond(withSuccess("""
                        [{"index": 2, "score": 4.5}, {"index": 1, "score": 1.5}, {"index": 0, "score": -3.0}]
                        """, MediaType.APPLICATION_JSON));
        AllergenWarning warning = new AllergenWarning("chleb", Set.of(Allergen.MILK));

        List<RecipeMatch> reranked = reranker.rerank("obiad z rybą",
                List.of(match(1, "Zupa"), match(2, "Ryba"), match(3, "Ryba z chlebem", warning)));

        assertThat(reranked).extracting(match -> match.recipe().id()).containsExactly(2L, 1L, 3L);
        assertThat(reranked).extracting(RecipeMatch::score).containsExactly(1.5, -3.0, 4.5);
        assertThat(reranked.getLast().warnings()).containsExactly(warning);
        server.verify();
    }

    @Test
    void doesNotAskAboutEmptyList() {
        assertThat(reranker.rerank("sushi", List.of())).isEmpty();
    }

    @Test
    void rejectsIncompleteAnswer() {
        server.expect(requestTo("http://reranker/rerank")).andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertThatIllegalStateException().isThrownBy(() -> reranker.rerank("ryba", List.of(match(1, "Ryba"))));
    }

    private static RecipeMatch match(long id, String title, AllergenWarning... warnings) {
        Recipe recipe = new Recipe(id, title, "Upiecz.", 25, 2, Set.of(MealType.DINNER, MealType.LUNCH),
                List.of(new RecipeIngredient("dorsz", BigDecimal.ONE, Unit.GRAM, Set.of(), Set.of())));
        return new RecipeMatch(recipe, 0.5, List.of(warnings));
    }
}
