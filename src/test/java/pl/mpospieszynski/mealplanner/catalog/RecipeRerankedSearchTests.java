package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.decision.DecisionPrompt;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.answer.ScoreAnswer;
import org.springframework.ai.decision.input.FieldsInput;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles({"hybrid", "rerank"})
@Transactional
class RecipeRerankedSearchTests {

    @Autowired
    private RecipeService recipeService;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @MockitoBean
    private DecisionModel decisionModel;

    /** Reranker dostaje więcej kandydatów, niż ma wynik, więc może wybrać przepis spoza początku listy. */
    @Test
    void ranksCandidatesBeforeCuttingTheResult() {
        given(embeddingModel.embed(anyString())).willAnswer(call -> {
            float[] vector = new float[1024];
            vector[0] = 1;
            vector[1] = call.<String>getArgument(0).startsWith("Zupa") ? 1 : 0;
            return vector;
        });
        given(decisionModel.call(any(DecisionPrompt.class))).willAnswer(call -> {
            DecisionPrompt prompt = call.getArgument(0);
            boolean soup = ((FieldsInput) prompt.getInstructions()).getFields().toString().contains("Zupa");
            return DecisionResponse.builder(prompt)
                    .answer("fit", ScoreAnswer.builder().value(soup ? 3 : 0).build())
                    .build();
        });
        for (String title : List.of("Placki", "Zupa")) {
            recipeService.saveShared(null, new NewRecipe(title, "Ugotuj.", 10, 1, Set.of(MealType.DINNER),
                    List.of(new NewRecipeIngredient("woda", BigDecimal.ONE, Unit.GRAM))));
        }

        assertThat(recipeService.search(null, "sushi", RecipeFilter.NONE, 1))
                .singleElement()
                .satisfies(match -> assertThat(match.recipe().title()).isEqualTo("Zupa"));
    }
}
