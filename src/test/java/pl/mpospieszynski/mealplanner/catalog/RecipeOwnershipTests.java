package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;
import pl.mpospieszynski.mealplanner.account.AccountService;

/** Ola ma własny przepis, Jan nie ma żadnego, a jeden przepis jest wspólny. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RecipeOwnershipTests {

    private final OidcUser ola = TestcontainersConfiguration.user("ola", "ola@example.com", true);
    private final OidcUser jan = TestcontainersConfiguration.user("jan", "jan@example.com", true);

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private AccountService accountService;

    @Autowired
    private RecipeService recipeService;

    @Autowired
    private RecipeRepository recipeRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    private long shared;
    private long olas;

    @BeforeEach
    void setUp() {
        float[] embedding = new float[1024];
        embedding[0] = 1;
        given(embeddingModel.embed(anyString())).willReturn(embedding);
        accountService.signIn(ola);
        accountService.signIn(jan);
        jdbcClient.sql("update app_user set status = 'APPROVED'").update();
        jdbcClient.sql("insert into ingredient (name, allergens, possible_allergens) values ('ryż', '{}', '{}')").update();
        jdbcClient.sql("""
                insert into product (ingredient_id, store, name, package_amount, package_unit, durable, estimated)
                select id, 'LIDL', name, 200, 'GRAM', true, false from ingredient
                """).update();
        shared = recipeService.saveShared(null, recipe("Ryż wspólny", MealType.LUNCH)).id();
        assertThat(postAs(ola, "/api/recipes", """
                {"title": "Ryż Oli", "instructions": "Ugotuj.", "totalTimeMinutes": 20, "servings": 2,
                 "mealTypes": ["DINNER"], "ingredients": [{"name": "ryż", "amount": 100, "unit": "GRAM"}]}
                """)).hasStatus(HttpStatus.CREATED);
        olas = jdbcClient.sql("select id from recipe where title = 'Ryż Oli'").query(Long.class).single();
    }

    @Test
    void onlyOwnerReadsRecipe() {
        assertThat(getAs(ola, "/api/recipes/" + olas)).hasStatusOk();
        assertThat(getAs(ola, "/api/recipes/" + olas + "/nutrition")).hasStatusOk();
        assertThat(getAs(jan, "/api/recipes/" + shared)).hasStatusOk();

        assertThat(getAs(jan, "/api/recipes/" + olas)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(getAs(jan, "/api/recipes/" + olas + "/nutrition")).hasStatus(HttpStatus.NOT_FOUND);
    }

    /** Administrator zatwierdza konta, ale nie zagląda do cudzych przepisów. */
    @Test
    void administratorDoesNotSeeOthersRecipes() {
        assertThat(mvc.get().uri("/api/recipes/" + olas)).hasStatus(HttpStatus.NOT_FOUND);
    }

    /** Podany w adresie właściciel nic nie zmienia, bo użytkownika znamy tylko z sesji. */
    @ParameterizedTest
    @ValueSource(strings = {"", "&userId=%d", "&ownerId=%d"})
    void searchFindsSharedAndOwnRecipes(String forged) {
        String path = "/api/recipes/search?query=ryż" + forged.formatted(accountService.getId(ola));

        assertThat(titles(getAs(ola, path))).containsExactlyInAnyOrder("Ryż wspólny", "Ryż Oli");
        assertThat(titles(getAs(jan, path))).containsExactly("Ryż wspólny");
    }

    @Test
    void fullTextSearchUsesTheSameRule() {
        assertThat(recipeRepository.findByWords(accountService.getId(ola), "ryż", RecipeFilter.NONE, new Long[0], 10))
                .hasSize(2);
        assertThat(recipeRepository.findByWords(accountService.getId(jan), "ryż", RecipeFilter.NONE, new Long[0], 10))
                .extracting(match -> match.recipe().id()).containsExactly(shared);
        assertThat(recipeRepository.findByWords(null, "ryż", RecipeFilter.NONE, new Long[0], 10))
                .extracting(match -> match.recipe().id()).containsExactly(shared);
    }

    @Test
    void planUsesOnlyVisibleRecipes() {
        String request = "{\"query\": \"ryż\", \"days\": 1, \"people\": 2, \"meals\": [\"DINNER\"]}";

        assertThat(postAs(ola, "/api/plans", request)).hasStatusOk();
        assertThat(postAs(jan, "/api/plans", request)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    /** Id cudzego przepisu wpisane do planu nie ujawnia jego treści. */
    @Test
    void swapAndDescriptionRejectOthersRecipe() {
        assertThat(postAs(jan, "/api/plans/swaps", """
                {"request": {"query": "ryż", "days": 1, "people": 2, "meals": ["LUNCH", "DINNER"]}, "store": "LIDL",
                 "meals": [{"day": 1, "type": "LUNCH", "recipeId": %d}, {"day": 1, "type": "DINNER", "recipeId": %d}],
                 "swap": {"day": 1, "type": "LUNCH"}}
                """.formatted(shared, olas))).hasStatus(HttpStatus.CONFLICT);
        assertThat(postAs(jan, "/api/plan-descriptions",
                "{\"meals\": [{\"day\": 1, \"type\": \"DINNER\", \"recipeId\": %d}]}".formatted(olas)))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(recipeService.findTitles(accountService.getId(jan))).containsOnlyKeys(shared);
    }

    @Test
    void importedRecipeCannotHaveOwner() {
        RecipeEmbedding embedding = new RecipeEmbedding("test-model", "hash", new float[1024]);

        assertThatThrownBy(() -> recipeRepository.save(
                "klucz", accountService.getId(ola), recipe("Ryż", MealType.DINNER), embedding))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recipeDisappearsWithAccount() {
        jdbcClient.sql("delete from app_user where id = :id").param("id", accountService.getId(ola)).update();

        assertThat(jdbcClient.sql("select id from recipe").query(Long.class).list()).containsExactly(shared);
    }

    private static NewRecipe recipe(String title, MealType meal) {
        return new NewRecipe(title, "Ugotuj.", 20, 2, Set.of(meal),
                List.of(new NewRecipeIngredient("ryż", new BigDecimal(100), Unit.GRAM)));
    }

    private MvcTestResult getAs(OidcUser user, String path) {
        return mvc.get().uri(path).with(oidcLogin().oidcUser(user)).exchange();
    }

    private MvcTestResult postAs(OidcUser user, String path, String body) {
        return mvc.post().uri(path).with(oidcLogin().oidcUser(user))
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private static List<String> titles(MvcTestResult result) {
        assertThat(result).hasStatusOk();
        String body = new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        return JsonPath.read(body, "$[*].recipe.title");
    }
}
