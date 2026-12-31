package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.clearInvocations;

import java.math.BigDecimal;
import java.util.Arrays;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles("full-text")
class RecipeFullTextSearchTests {

    @Autowired
    private RecipeService recipeService;

    @Autowired
    private IngredientService ingredientService;

    @Autowired
    private IngredientRepository ingredientRepository;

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
    void findsInflectedWordsWithoutEmbeddingTheQuery() {
        save(null, "Zupa pomidorowa", "Gotuj.", "makaron");
        save(null, "Omlet", "Usmaż.", "mleko");
        clearInvocations(embeddingModel);

        assertThat(titles("mam ochotę na zupę pomidorową")).containsExactly("Zupa pomidorowa");
        assertThat(titles("coś z makaronem")).containsExactly("Zupa pomidorowa");
        then(embeddingModel).shouldHaveNoInteractions();
    }

    @Test
    void ranksTitleAboveIngredientsAboveInstructions() {
        save(null, "Placki", "Podawaj z serem.", "mąka");
        save(null, "Zapiekanka", "Upiecz.", "ser");
        save(null, "Ser smażony", "Usmaż.", "mąka");

        assertThat(titles("ser")).containsExactly("Ser smażony", "Zapiekanka", "Placki");
    }

    @Test
    void returnsIngredientsAndPositiveScore() {
        save(null, "Omlet", "Usmaż.", "mleko");

        RecipeMatch match = recipeService.search(null, "omlet", RecipeFilter.NONE).getFirst();

        assertThat(match.recipe().ingredients()).extracting(RecipeIngredient::name).containsExactly("mleko");
        assertThat(match.score()).isPositive();
    }

    @Test
    void findsNothingWhenNoWordMatches() {
        save(null, "Omlet", "Usmaż z masłem.", "mleko");

        assertThat(titles("sushi")).isEmpty();
        assertThat(titles("coś z")).isEmpty();
        assertThat(titles("' | !( :*")).isEmpty();
    }

    @Test
    void forgetsWordsOfReplacedRecipe() {
        save("klucz", "Omlet", "Usmaż.", "mleko");
        save("klucz", "Kasza", "Ugotuj.", "woda");

        assertThat(titles("omlet mleko")).isEmpty();
        assertThat(titles("kasza")).containsExactly("Kasza");
        assertThat(titles("woda")).containsExactly("Kasza");
    }

    @Test
    void findsRecipeByNewIngredientNameAfterMerge() {
        save(null, "Pasta", "Zmiksuj.", "cieciorka");
        save(null, "Gulasz", "Gotuj.", "ciecierzyca");
        long target = ingredientRepository.findByNameOrAlias("ciecierzyca").orElseThrow().id();

        ingredientService.addAlias(target, "cieciorka", null);

        assertThat(titles("ciecierzyca")).containsExactlyInAnyOrder("Pasta", "Gulasz");
    }

    @Test
    void appliesFilter() {
        save(null, "Zupa mleczna", "Gotuj.", "mleko");
        save(null, "Zupa jarzynowa", "Gotuj.", "marchew");

        assertThat(recipeService.search(null, "zupa", new RecipeFilter(null, Set.of("mleko"), null, null, null, null, false)))
                .extracting(match -> match.recipe().title()).containsExactly("Zupa jarzynowa");
    }

    private List<String> titles(String query) {
        return recipeService.search(null, query, RecipeFilter.NONE).stream().map(match -> match.recipe().title()).toList();
    }

    private void save(String importKey, String title, String instructions, String... ingredients) {
        recipeService.saveShared(importKey, new NewRecipe(title, instructions, 10, 1, Set.of(MealType.DINNER),
                Arrays.stream(ingredients)
                        .map(name -> new NewRecipeIngredient(name, BigDecimal.ONE, Unit.GRAM))
                        .toList()));
    }
}
