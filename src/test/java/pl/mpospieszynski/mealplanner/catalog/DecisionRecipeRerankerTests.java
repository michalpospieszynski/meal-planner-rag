package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.ai.decision.DecisionPrompt;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.answer.ScoreAnswer;
import org.springframework.ai.decision.input.FieldsInput;

class DecisionRecipeRerankerTests {

    private final List<DecisionPrompt> prompts = new ArrayList<>();

    @Test
    void ordersByScoreAndKeepsUncertainRecipesLast() {
        RecipeMatch weak = match(1, "Zupa", List.of());
        RecipeMatch best = match(2, "Ryba", List.of());
        RecipeMatch uncertain = match(3, "Ryba z chlebem", List.of(new AllergenWarning("chleb", Set.of(Allergen.MILK))));

        List<RecipeMatch> reranked = rerank(Map.of("Zupa", 0.4, "Ryba", 2.5, "Ryba z chlebem", 2.9), weak, best, uncertain);

        assertThat(reranked).extracting(match -> match.recipe().id()).containsExactly(2L, 1L, 3L);
        assertThat(reranked).extracting(RecipeMatch::score).containsExactly(2.5, 0.4, 2.9);
        assertThat(reranked.getLast().warnings()).isEqualTo(uncertain.warnings());
    }

    @Test
    void keepsSearchOrderForEqualScores() {
        List<RecipeMatch> reranked =
                rerank(Map.of("B", 1.0, "A", 1.0), match(2, "B", List.of()), match(1, "A", List.of()));

        assertThat(reranked).extracting(match -> match.recipe().id()).containsExactly(2L, 1L);
    }

    @Test
    void modelSeesRequestAndRecipe() {
        rerank(Map.of("Ryba", 1.0), match(1, "Ryba", List.of()));

        assertThat(prompts).singleElement().satisfies(prompt -> assertThat(((FieldsInput) prompt.getInstructions()).getFields().toString())
                .contains("obiad z rybą", "Ryba", "kolacja", "25 min", "dorsz", "Upiecz."));
    }

    private List<RecipeMatch> rerank(Map<String, Double> scores, RecipeMatch... candidates) {
        return new DecisionRecipeReranker(prompt -> {
            prompts.add(prompt);
            String title = scores.keySet().stream()
                    .filter(key -> ((FieldsInput) prompt.getInstructions()).getFields().toString().contains(key + "\nPosiłki"))
                    .findFirst().orElseThrow();
            return DecisionResponse.builder(prompt)
                    .answer("fit", ScoreAnswer.builder().value(scores.get(title)).build())
                    .build();
        }).rerank("obiad z rybą", List.of(candidates));
    }

    private static RecipeMatch match(long id, String title, List<AllergenWarning> warnings) {
        Recipe recipe = new Recipe(id, title, "Upiecz.", 25, 2, Set.of(MealType.DINNER),
                List.of(new RecipeIngredient("dorsz", BigDecimal.ONE, Unit.GRAM, Set.of(), Set.of())));
        return new RecipeMatch(recipe, 0.5, warnings);
    }
}
