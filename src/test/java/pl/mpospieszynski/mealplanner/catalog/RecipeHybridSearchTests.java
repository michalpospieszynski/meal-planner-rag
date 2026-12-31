package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;

/** Wektory ustawiają kolejność: Placki, Zupa, Kasza. Słowo z zapytania ma tylko Kasza i dalej w kolejce Zupa. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles("hybrid")
@Transactional
class RecipeHybridSearchTests {

    @Autowired
    private RecipeService recipeService;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @BeforeEach
    void setUp() {
        given(embeddingModel.embed(anyString())).willAnswer(call -> {
            String text = call.getArgument(0);
            float[] vector = new float[1024];
            vector[0] = 1;
            vector[1] = text.startsWith("Kasza") ? 2 : text.startsWith("Zupa") ? 1 : 0;
            return vector;
        });
        save("Kasza z grzybami", "Ugotuj.", "kasza");
        save("Placki", "Usmaż.", "mąka");
        save("Zupa", "Dodaj grzyby.", "woda");
    }

    @Test
    void combinesMeaningAndWords() {
        List<RecipeMatch> matches = recipeService.search(null, "grzyby", RecipeFilter.NONE);

        // Zupa: 2. i 2. miejsce, Kasza: 3. i 1., Placki: tylko 1. według znaczenia.
        assertThat(titles(matches)).containsExactly("Kasza z grzybami", "Zupa", "Placki");
    }

    @Test
    void usesOnlyMeaningWhenNoWordMatches() {
        assertThat(titles(recipeService.search(null, "sushi", RecipeFilter.NONE)))
                .containsExactly("Placki", "Zupa", "Kasza z grzybami");
    }

    /** Listy są łączone przed ucięciem, więc krótki wynik to początek długiego. */
    @Test
    void shortResultIsPrefixOfLongOne() {
        assertThat(titles(recipeService.search(null, "grzyby", RecipeFilter.NONE, 1))).containsExactly("Kasza z grzybami");
    }

    @Test
    void appliesFilterToBothSearches() {
        assertThat(titles(recipeService.search(null, "grzyby", new RecipeFilter(null, Set.of("kasza"), null, null, null, null, false))))
                .containsExactly("Zupa", "Placki");
    }

    private static List<String> titles(List<RecipeMatch> matches) {
        return matches.stream().map(match -> match.recipe().title()).toList();
    }

    private void save(String title, String instructions, String ingredient) {
        recipeService.saveShared(null, new NewRecipe(title, instructions, 10, 1, Set.of(MealType.DINNER),
                List.of(new NewRecipeIngredient(ingredient, BigDecimal.ONE, Unit.GRAM))));
    }
}
