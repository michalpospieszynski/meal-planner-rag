package pl.mpospieszynski.mealplanner.planning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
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
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.NewRecipe;
import pl.mpospieszynski.mealplanner.catalog.NewRecipeIngredient;
import pl.mpospieszynski.mealplanner.catalog.RecipeService;
import pl.mpospieszynski.mealplanner.catalog.Unit;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SavedPlanApiTests {

    private final OidcUser ola = TestcontainersConfiguration.user("ola", "ola@example.com", true);
    private final OidcUser jan = TestcontainersConfiguration.user("jan", "jan@example.com", true);
    private final UUID id = UUID.randomUUID();

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private AccountService accountService;

    @Autowired
    private RecipeService recipeService;

    @Autowired
    private JdbcClient jdbcClient;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    /** Prawdziwy plan z ostrzeżeniem: chleb może zawierać mleko, które prośba wyklucza. */
    private String plan;

    @BeforeEach
    void setUp() {
        float[] embedding = new float[1024];
        embedding[0] = 1;
        given(embeddingModel.embed(anyString())).willReturn(embedding);
        accountService.signIn(ola);
        accountService.signIn(jan);
        jdbcClient.sql("update app_user set status = 'APPROVED'").update();
        jdbcClient.sql("""
                insert into ingredient (name, allergens, possible_allergens, staple) values
                    ('chleb', '{GLUTEN}', '{MILK}', true), ('kawior', '{FISH}', '{}', false)
                """).update();
        jdbcClient.sql("""
                insert into product (ingredient_id, store, name, package_amount, package_unit, durable, estimated)
                select id, 'LIDL', 'Chleb żytni', 250, 'GRAM', false, false from ingredient where name = 'chleb'
                """).update();
        recipe("Kanapka", "chleb");
        recipe("Tost z kawiorem", "chleb", "kawior");
        plan = body(mvc.post().uri("/api/plans").contentType(MediaType.APPLICATION_JSON).content("""
                {"query": "coś dobrego", "days": 2, "people": 2, "meals": ["DINNER"], "withoutAllergens": ["MILK"],
                 "targets": [{"energyKcal": 1700}, null]}
                """).exchange());
        assertThat(plan).contains("\"warnings\":[{\"ingredient\":\"chleb\",\"allergens\":[\"MILK\"]}]");
    }

    @Test
    void savedPlanIsTheSameAsCalculated() {
        consent(ola, true);

        assertThat(save(ola, id, plan)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(get(ola, id)).hasStatusOk().bodyJson().extractingPath("$.id").isEqualTo(id.toString());
        assertThat(get(ola, id)).bodyJson().isLenientlyEqualTo("{\"plan\": " + plan + "}");
        assertThat(list(ola)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                [{"id": "%s", "days": 2, "people": 2, "store": "LIDL", "secondStore": null}]
                """.formatted(id));
        assertThat(list(ola)).bodyJson().extractingPath("$[0].dishes").asArray()
                .containsExactlyInAnyOrder("Kanapka", "Tost z kawiorem");
    }

    @Test
    void laterRecipeChangeDoesNotChangeSavedPlan() {
        save(ola, id, plan);

        jdbcClient.sql("delete from recipe").update();

        assertThat(get(ola, id)).hasStatusOk().bodyText().contains("Kanapka", "Ugotuj.");
    }

    @Test
    void savingAgainReplacesPlanAndKeepsDate() {
        save(ola, id, plan);
        jdbcClient.sql("update saved_plan set saved_at = '2027-01-01T12:00:00Z'").update();

        assertThat(save(ola, id, plan.replace("Kanapka", "Grzanka"))).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(get(ola, id)).bodyText().contains("Grzanka").doesNotContain("Kanapka");
        assertThat(jdbcClient.sql("select saved_at from saved_plan").query(OffsetDateTime.class).single().toInstant())
                .isEqualTo("2027-01-01T12:00:00Z");
    }

    @Test
    void someoneElsesPlanLooksLikeMissingOne() {
        save(ola, id, plan);

        assertThat(get(jan, id)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(list(jan)).bodyJson().isStrictlyEqualTo("[]");
        assertThat(delete(jan, id)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(save(jan, id, plan.replace("Kanapka", "Grzanka"))).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(get(ola, id)).hasStatusOk().bodyText().contains("Kanapka").doesNotContain("Grzanka");
    }

    @Test
    void deletedPlanDisappears() {
        save(ola, id, plan);

        assertThat(delete(ola, id)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(get(ola, id)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(list(ola)).bodyJson().isStrictlyEqualTo("[]");
        assertThat(delete(ola, id)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void newestPlanIsFirst() {
        UUID newer = UUID.randomUUID();
        save(ola, id, plan);
        save(ola, newer, plan);
        jdbcClient.sql("update saved_plan set saved_at = saved_at - interval '1 day' where id = :id").param("id", id).update();

        assertThat(list(ola)).bodyJson().extractingPath("$[*].id").asArray()
                .containsExactly(newer.toString(), id.toString());
    }

    /** Ostrzeżenie zdradza wykluczony alergen, więc trafia do bazy tylko za zgodą i znika razem z nią. */
    @Test
    void allergenWarningsAreStoredOnlyWithConsent() {
        save(ola, id, plan);
        assertWarnings(null, null);

        consent(ola, true);
        save(ola, id, plan);
        assertThat(storedPlans()).allMatch(stored -> stored.contains("\"MILK\"], \"ingredient\": \"chleb\""));

        consent(jan, false);
        assertThat(storedPlans()).allMatch(stored -> stored.contains("\"MILK\"], \"ingredient\": \"chleb\""));

        consent(ola, false);
        assertWarnings(null, null);
        assertThat(list(ola)).bodyJson().extractingPath("$[0].dishes").asArray().hasSize(2);
    }

    @Test
    void numberOfPlansIsLimitedButSavedOneCanStillChange() {
        save(ola, id, plan);
        jdbcClient.sql("""
                        insert into saved_plan (user_id, id, plan)
                        select user_id, gen_random_uuid(), plan from saved_plan, generate_series(2, :max)
                        """).param("max", SavedPlanService.MAX_PLANS).update();

        assertThat(save(ola, UUID.randomUUID(), plan)).hasStatus(HttpStatus.CONFLICT);
        assertThat(save(ola, id, plan)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(save(jan, id, plan)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void tooLargePlanIsRejected() {
        String instructions = "a".repeat(SavedPlanService.MAX_JSON_LENGTH);

        assertThat(save(ola, id, plan.replace("Ugotuj.", instructions))).hasStatus(HttpStatus.CONTENT_TOO_LARGE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"meals\":", "\"store\":\"LIDL\",\"secondStore\"", "\"nutrition\":", "\"portions\":", "\"title\":"})
    void incompletePlanIsRejected(String field) {
        assertThat(plan).contains(field);

        assertThat(save(ola, id, plan.replace(field, "\"x\":1,\"y" + field.substring(1)))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(list(ola)).bodyJson().isStrictlyEqualTo("[]");
    }

    private void assertWarnings(Object... expected) {
        assertThat(get(ola, id)).bodyJson().extractingPath("$.plan.meals[*].warnings").asArray().containsExactly(expected);
    }

    private List<String> storedPlans() {
        return jdbcClient.sql("select plan::text from saved_plan").query(String.class).list();
    }

    private void consent(OidcUser user, boolean consent) {
        assertThat(mvc.put().uri("/api/preferences").with(oidcLogin().oidcUser(user))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"withoutGroups": [], "withoutIngredients": [], "withoutAllergens": [], "allergenConsent": %s}
                        """.formatted(consent))).hasStatusOk();
    }

    private MvcTestResult save(OidcUser user, UUID planId, String body) {
        return mvc.put().uri("/api/saved-plans/{id}", planId).with(oidcLogin().oidcUser(user))
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private MvcTestResult get(OidcUser user, UUID planId) {
        return mvc.get().uri("/api/saved-plans/{id}", planId).with(oidcLogin().oidcUser(user)).exchange();
    }

    private MvcTestResult delete(OidcUser user, UUID planId) {
        return mvc.delete().uri("/api/saved-plans/{id}", planId).with(oidcLogin().oidcUser(user)).exchange();
    }

    private MvcTestResult list(OidcUser user) {
        return mvc.get().uri("/api/saved-plans").with(oidcLogin().oidcUser(user)).exchange();
    }

    private static String body(MvcTestResult result) {
        assertThat(result).hasStatusOk();
        return new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private void recipe(String title, String... ingredients) {
        recipeService.saveShared(null, new NewRecipe(title, "Ugotuj.", 20, 2, Set.of(MealType.DINNER), List.of(ingredients)
                .stream().map(name -> new NewRecipeIngredient(name, new BigDecimal(100), Unit.GRAM)).toList()));
    }
}
