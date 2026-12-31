package pl.mpospieszynski.mealplanner.description;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.times;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.NewRecipe;
import pl.mpospieszynski.mealplanner.catalog.NewRecipeIngredient;
import pl.mpospieszynski.mealplanner.catalog.RecipeService;
import pl.mpospieszynski.mealplanner.catalog.Unit;
import pl.mpospieszynski.mealplanner.description.PlanDescriber.Sentence;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DescriptionApiTests {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private RecipeService recipeService;

    @Autowired
    private JdbcClient jdbcClient;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @MockitoBean
    private PlanDescriber planDescriber;

    private long soup;
    private long salad;

    @BeforeEach
    void addRecipes() {
        given(embeddingModel.embed(anyString())).willReturn(new float[1024]);
        soup = save("Zupa z dyni", "dynia", "sól");
        salad = save("Sałatka z dynią", "dynia", "sól");
        jdbcClient.sql("""
                insert into product (ingredient_id, store, name, package_amount, package_unit, durable, estimated)
                select id, 'LIDL', name, 500, 'GRAM', name = 'sól', true from ingredient where name in ('dynia', 'sól')
                """).update();
    }

    @Test
    void describesPlanUsingFactsFromDatabase() {
        given(planDescriber.describe(anyString(), anyList())).willReturn(List.of(good()));

        assertThat(describe(soup, salad)).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"sentences": [{"text": "Dynię zużyjesz w zupie i sałatce.", "recipeIds": [%d, %d]}], "attempts": 1}
                """.formatted(soup, salad));

        ArgumentCaptor<String> facts = ArgumentCaptor.forClass(String.class);
        then(planDescriber).should().describe(facts.capture(), anyList());
        assertThat(facts.getValue())
                .contains("- dzień 1, obiad, id " + soup + ": Zupa z dyni (")
                .contains("- dynia: id " + soup + ", " + salad)
                .doesNotContain("- sól: id");
    }

    @Test
    void repeatsOnceWithListOfProblems() {
        given(planDescriber.describe(anyString(), anyList()))
                .willReturn(List.of(new Sentence("Zupa z dyni", List.of(-1L))))
                .willReturn(List.of(good()));

        assertThat(describe(soup, salad)).hasStatusOk().bodyJson().extractingPath("$.attempts").isEqualTo(2);

        then(planDescriber).should().describe(anyString(), argThat(problems ->
                problems.contains("dania o id -1 nie ma w planie")));
    }

    @Test
    void returnsNoDescriptionAfterSecondMistake() {
        given(planDescriber.describe(anyString(), anyList()))
                .willReturn(List.of(new Sentence("Zupa na 3 dni", List.of(soup))));

        assertThat(describe(soup, salad)).hasStatusOk().bodyJson()
                .isStrictlyEqualTo("{\"sentences\": [], \"attempts\": 2}");
        then(planDescriber).should(times(2)).describe(any(), anyList());
    }

    @Test
    void rejectsUnknownRecipe() {
        assertThat(describe(-5, soup)).hasStatus(HttpStatus.BAD_REQUEST);
        then(planDescriber).shouldHaveNoInteractions();
    }

    private Sentence good() {
        return new Sentence("Dynię zużyjesz w zupie i sałatce.", List.of(soup, salad));
    }

    private long save(String title, String... ingredients) {
        return recipeService.saveShared(null, new NewRecipe(title, "Ugotuj.", 20, 2, Set.of(MealType.LUNCH),
                Arrays.stream(ingredients)
                        .map(name -> new NewRecipeIngredient(name, new BigDecimal(100), Unit.GRAM))
                        .toList())).id();
    }

    private MvcTestResult describe(long lunch, long dinner) {
        return mvc.post().uri("/api/plan-descriptions").contentType(MediaType.APPLICATION_JSON).content("""
                {"meals": [{"day": 1, "type": "LUNCH", "recipeId": %d}, {"day": 1, "type": "DINNER", "recipeId": %d}]}
                """.formatted(lunch, dinner)).exchange();
    }
}
