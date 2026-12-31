package pl.mpospieszynski.mealplanner.usage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.times;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;

import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;
import pl.mpospieszynski.mealplanner.account.AccountService;
import pl.mpospieszynski.mealplanner.language.LanguageModel;

/** Limit to dwa zapytania do AI i dwa zapisane przepisy dziennie. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {"mealplanner.daily-limits.ai-requests=2", "mealplanner.daily-limits.saved-recipes=2"})
@AutoConfigureMockMvc
@Transactional
class UsageLimitTests {

    private final OidcUser ola = TestcontainersConfiguration.user("ola", "ola@example.com", true);
    private final OidcUser jan = TestcontainersConfiguration.user("jan", "jan@example.com", true);

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private AccountService accountService;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private UsageLimiter usageLimiter;

    @MockitoBean
    private LanguageModel languageModel;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @BeforeEach
    void setUp() {
        given(embeddingModel.embed(anyString())).willReturn(new float[1024]);
        accountService.signIn(ola);
        accountService.signIn(jan);
        jdbcClient.sql("update app_user set status = 'APPROVED'").update();
    }

    /** Po wykorzystaniu limitu każde z tych żądań kończy się, zanim model o cokolwiek zostanie zapytany. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            /api/recipe-drafts           | {"text": "Zupa"}
            /api/recipe-drafts/from-link | {"url": "https://example.com/"}
            /api/plan-requests           | {"text": "Obiady na 3 dni"}
            """)
    void rejectsRequestsOverLimitWithoutAskingModel(String path, String body) {
        useUpAiRequests(ola);

        assertThat(post(ola, path, body)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        then(languageModel).shouldHaveNoInteractions();
    }

    @Test
    void rejectsFileOverLimit() {
        useUpAiRequests(ola);

        assertThat(mvc.post().uri("/api/recipe-drafts/from-file").multipart()
                .file(new MockMultipartFile("file", new byte[] {1})).with(oidcLogin().oidcUser(ola)))
                .hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        then(languageModel).shouldHaveNoInteractions();
    }

    @Test
    void rejectsDescriptionOverLimit() {
        long recipeId = jdbcClient.sql("""
                        insert into recipe (title, instructions, total_time_minutes, servings, meal_types)
                        values ('Zupa', 'Ugotuj.', 20, 2, '{LUNCH}') returning id
                        """).query(Long.class).single();
        useUpAiRequests(ola);

        assertThat(post(ola, "/api/plan-descriptions",
                "{\"meals\": [{\"day\": 1, \"type\": \"LUNCH\", \"recipeId\": %d}]}".formatted(recipeId)))
                .hasStatus(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void savedRecipesHaveOwnLimit() {
        useUpAiRequests(ola);

        assertThat(save(ola, 1)).hasStatus(HttpStatus.CREATED);
        assertThat(save(ola, 1)).hasStatus(HttpStatus.CREATED);
        assertThat(save(ola, 1)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(jdbcClient.sql("select count(*) from recipe").query(Integer.class).single()).isEqualTo(2);
    }

    @Test
    void everyUserHasOwnLimit() {
        assertThat(save(ola, 1)).hasStatus(HttpStatus.CREATED);
        assertThat(save(ola, 1)).hasStatus(HttpStatus.CREATED);

        assertThat(save(jan, 1)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void limitRenewsNextDay() {
        useUpAiRequests(ola);
        jdbcClient.sql("update daily_usage set day = day - 1").update();

        useUpAiRequests(ola);
        assertThat(post(ola, "/api/recipe-drafts", "{\"text\": \"Zupa\"}")).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void failedSaveDoesNotCount() {
        given(embeddingModel.embed(anyString())).willThrow(new TransientAiException("Ollama nie działa"));

        assertThat(save(ola, 1)).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(jdbcClient.sql("select count(*) from daily_usage").query(Integer.class).single()).isZero();
    }

    /** Bez tej granicy jeden przepis mógłby wysłać do płatnego modelu dowolnie wiele nazw. */
    @Test
    void recipeHasLimitedNumberOfIngredients() {
        assertThat(save(ola, 50)).hasStatus(HttpStatus.CREATED);
        assertThat(save(ola, 51)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private void useUpAiRequests(OidcUser user) {
        long userId = accountService.getId(user);
        usageLimiter.use(userId, UsageKind.AI_REQUEST);
        usageLimiter.use(userId, UsageKind.AI_REQUEST);
    }

    private MvcTestResult save(OidcUser user, int ingredients) {
        String items = IntStream.range(0, ingredients)
                .mapToObj("{\"name\": \"składnik %d\", \"amount\": 1, \"unit\": \"GRAM\"}"::formatted)
                .collect(Collectors.joining(", "));
        return post(user, "/api/recipes", """
                {"title": "Zupa", "instructions": "Ugotuj.", "totalTimeMinutes": 20, "servings": 2,
                 "mealTypes": ["LUNCH"], "ingredients": [%s]}
                """.formatted(items));
    }

    private MvcTestResult post(OidcUser user, String path, String body) {
        return mvc.post().uri(path).with(oidcLogin().oidcUser(user))
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }
}
