package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;

/** Wszystkie przepisy mają taki sam wektor poza "bliskimi", więc o wyniku decyduje filtr. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class RecipeFilterTests {

    @Autowired
    private RecipeService recipeService;

    @Autowired
    private JdbcClient jdbcClient;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @BeforeEach
    void setUp() {
        given(embeddingModel.embed(anyString())).willAnswer(call -> {
            float[] vector = new float[1024];
            vector[0] = 1;
            vector[1] = call.<String>getArgument(0).startsWith("Daleki") ? 1 : 0;
            return vector;
        });
        jdbcClient.sql("""
                insert into ingredient (name, allergens, possible_allergens) values
                    ('ryż', '{}', '{}'), ('mleko', '{MILK}', '{}'), ('chleb', '{GLUTEN}', '{MILK,NUTS}'),
                    ('bułka', '{}', null), ('nowość', null, null)
                """).update();
    }

    @Test
    void withoutFilterReturnsEverythingWithoutWarnings() {
        save("Mleczny", "mleko");
        save("Kanapka", "chleb");
        save("Nowy", "nowość");

        assertThat(search(RecipeFilter.NONE)).extracting(match -> match.recipe().title())
                .containsExactly("Mleczny", "Kanapka", "Nowy");
        assertThat(search(RecipeFilter.NONE)).allSatisfy(match -> assertThat(match.warnings()).isEmpty());
    }

    @Test
    void rejectsPresentAndUnknownAllergens() {
        save("Mleczny", "ryż", "mleko");
        save("Nowy", "nowość");
        save("Ryżowy", "ryż");

        assertThat(titles(without(Allergen.MILK))).containsExactly("Ryżowy");
        assertThat(titles(without(Allergen.EGGS, Allergen.MILK))).containsExactly("Ryżowy");
    }

    /** Pewny przepis wyprzedza niepewny także wtedy, gdy gorzej pasuje do zapytania. */
    @Test
    void uncertainRecipesOnlyFillUpTheResult() {
        save("Kanapka", "chleb", "ryż", "chleb");
        save("Bułka", "bułka");
        save("Daleki ryż", "ryż");

        List<RecipeMatch> matches = search(without(Allergen.MILK, Allergen.SOYBEANS));

        assertThat(matches).extracting(match -> match.recipe().title())
                .containsExactly("Daleki ryż", "Kanapka", "Bułka");
        assertThat(matches).extracting(RecipeMatch::warnings).containsExactly(
                List.of(),
                List.of(new AllergenWarning("chleb", Set.of(Allergen.MILK))),
                List.of(new AllergenWarning("bułka", Set.of(Allergen.MILK, Allergen.SOYBEANS))));
        assertThat(recipeService.search(null, "coś", without(Allergen.MILK), 1))
                .extracting(match -> match.recipe().title()).containsExactly("Daleki ryż");
    }

    @Test
    void possibleAllergenThatIsNotExcludedDoesNotMatter() {
        save("Kanapka", "chleb");

        assertThat(search(without(Allergen.EGGS)).getFirst().warnings()).isEmpty();
    }

    @Test
    void rejectsExcludedIngredientAlsoByAlias() {
        jdbcClient.sql("""
                insert into ingredient_alias (name, ingredient_id) select 'pieczywo', id from ingredient where name = 'chleb'
                """).update();
        save("Kanapka", "ryż", "chleb");
        save("Ryżowy", "ryż");

        assertThat(titles(new RecipeFilter(null, Set.of(" Pieczywo "), null, null, null, null, false))).containsExactly("Ryżowy");
    }

    @Test
    void refusesUnknownExcludedIngredient() {
        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> search(new RecipeFilter(null, Set.of("chlep"), null, null, null, null, false)))
                .withMessageContaining("chlep");
    }

    @Test
    void rejectsExcludedAndUnknownGroups() {
        saveOnePerGroup();

        assertThat(titles(new RecipeFilter(null, null, null, null, Set.of(FoodGroup.CHEESE), null, false)))
                .containsExactly("Mięsny", "Miodowy", "Mleczny", "Ryżowy");
        assertThat(titles(new RecipeFilter(null, null, null, null, Set.of(FoodGroup.DAIRY), null, false)))
                .containsExactly("Mięsny", "Miodowy", "Ryżowy");
    }

    @Test
    void dietExcludesItsGroupsTogetherWithTheGivenOnes() {
        saveOnePerGroup();

        assertThat(titles(new RecipeFilter(null, null, null, null, null, Diet.VEGETARIAN, false)))
                .containsExactly("Miodowy", "Mleczny", "Serowy", "Ryżowy");
        assertThat(titles(new RecipeFilter(null, null, null, null, Set.of(FoodGroup.HONEY), Diet.VEGETARIAN, false)))
                .containsExactly("Mleczny", "Serowy", "Ryżowy");
        assertThat(titles(new RecipeFilter(null, null, null, null, null, Diet.VEGAN, false))).containsExactly("Ryżowy");
    }

    /** "Nowy" ma składnik o nieznanych grupach. */
    private void saveOnePerGroup() {
        jdbcClient.sql("""
                insert into ingredient (name, food_groups) values
                    ('schab', '{MEAT}'), ('miód', '{HONEY}'), ('feta', '{DAIRY,CHEESE}')
                """).update();
        jdbcClient.sql("""
                update ingredient set food_groups = case name when 'mleko' then '{DAIRY}'::text[] else '{}' end
                where name in ('mleko', 'ryż')
                """).update();
        save("Mięsny", "ryż", "schab");
        save("Miodowy", "miód");
        save("Mleczny", "mleko");
        save("Serowy", "feta");
        save("Nowy", "nowość");
        save("Ryżowy", "ryż");
    }

    @Test
    void limitsTimeInclusivelyAndMeal() {
        save("Szybki obiad", 15, MealType.LUNCH);
        save("Długi obiad", 16, MealType.LUNCH);
        save("Szybka kolacja", 15, MealType.DINNER);

        assertThat(titles(new RecipeFilter(null, null, 15, null, null, null, false))).containsExactly("Szybki obiad", "Szybka kolacja");
        assertThat(titles(new RecipeFilter(null, null, null, MealType.LUNCH, null, null, false)))
                .containsExactly("Szybki obiad", "Długi obiad");
        assertThat(titles(new RecipeFilter(null, null, 15, MealType.LUNCH, null, null, false))).containsExactly("Szybki obiad");
    }

    private static RecipeFilter without(Allergen... allergens) {
        return new RecipeFilter(Set.of(allergens), null, null, null, null, null, false);
    }

    private List<RecipeMatch> search(RecipeFilter filter) {
        return recipeService.search(null, "coś", filter);
    }

    private List<String> titles(RecipeFilter filter) {
        return search(filter).stream().map(match -> match.recipe().title()).toList();
    }

    private void save(String title, String... ingredients) {
        save(title, 10, MealType.DINNER, ingredients);
    }

    private void save(String title, int minutes, MealType mealType, String... ingredients) {
        recipeService.saveShared(null, new NewRecipe(title, "Zrób.", minutes, 1, Set.of(mealType),
                Arrays.stream(ingredients.length == 0 ? new String[] {"ryż"} : ingredients)
                        .map(name -> new NewRecipeIngredient(name, BigDecimal.ONE, Unit.GRAM))
                        .toList()));
    }
}
