package pl.mpospieszynski.mealplanner.catalog;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.decision.DecisionPrompt;
import org.springframework.ai.decision.question.ScoreQuestion;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Pyta model decyzyjny osobno o każdy przepis. Poziomy odpowiadają ocenom 0-3 ze zbioru testowego,
 * a punktacja to średnia poziomów ważona ich prawdopodobieństwem, np. 2,4.
 */
@Component
@ConditionalOnProperty(name = "mealplanner.search.reranker", havingValue = "decision")
class DecisionRecipeReranker implements RecipeReranker {

    private static final String FIT = "fit";

    private static final ScoreQuestion QUESTION = ScoreQuestion.builder()
            .text("How well does the `recipe` satisfy the user's `request` for a meal?")
            .level("unrelated", "The recipe is not what the user asked for")
            .level("weak", "The recipe only loosely relates to the request or misses an important condition")
            .level("good", "The recipe satisfies the request, but is not an ideal choice")
            .level("ideal", "The recipe is exactly what the user asked for")
            .build();

    private final DecisionModel decisionModel;

    DecisionRecipeReranker(DecisionModel decisionModel) {
        this.decisionModel = decisionModel;
    }

    @Override
    public List<RecipeMatch> rerank(String query, List<RecipeMatch> candidates) {
        return candidates.stream()
                .map(match -> match.withScore(score(query, match.recipe())))
                .sorted(RecipeMatch.BEST_FIRST)
                .toList();
    }

    private double score(String query, Recipe recipe) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("request", query);
        fields.put("recipe", describe(recipe));
        return decisionModel.call(DecisionPrompt.builder().fields(fields).question(FIT, QUESTION).build())
                .getScore(FIT)
                .getValue();
    }

    private static String describe(Recipe recipe) {
        String ingredients = recipe.ingredients().stream().map(RecipeIngredient::name).collect(Collectors.joining(", "));
        String meals = recipe.mealTypes().stream().sorted().map(Enum::name).collect(Collectors.joining(", "));
        return "%s\nMeals: %s\nTime: %d min\nIngredients: %s\n%s".formatted(
                recipe.title(), meals, recipe.totalTimeMinutes(), ingredients, recipe.instructions());
    }
}
