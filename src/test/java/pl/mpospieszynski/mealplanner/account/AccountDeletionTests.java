package pl.mpospieszynski.mealplanner.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;

/** Ola i Jan mają po jednym przepisie i zapisane preferencje. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AccountDeletionTests {

    private final OidcUser ola = TestcontainersConfiguration.user("ola", "ola@example.com", true);
    private final OidcUser jan = TestcontainersConfiguration.user("jan", "jan@example.com", true);

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private AccountService accountService;

    @Autowired
    private JdbcClient jdbcClient;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @BeforeEach
    void setUp() {
        given(embeddingModel.embed(anyString())).willReturn(new float[1024]);
        for (OidcUser user : new OidcUser[] {ola, jan}) {
            accountService.signIn(user);
            setStatus(user, AccountStatus.APPROVED);
            assertThat(mvc.post().uri("/api/recipes").with(oidcLogin().oidcUser(user))
                    .contentType(MediaType.APPLICATION_JSON).content("""
                            {"title": "Przepis %s", "instructions": "Ugotuj.", "totalTimeMinutes": 20, "servings": 2,
                             "mealTypes": ["DINNER"], "ingredients": [{"name": "ryż", "amount": 100, "unit": "GRAM"}]}
                            """.formatted(user.getSubject()))).hasStatus(HttpStatus.CREATED);
            assertThat(mvc.put().uri("/api/preferences").with(oidcLogin().oidcUser(user))
                    .contentType(MediaType.APPLICATION_JSON).content("""
                            {"withoutGroups": [], "withoutIngredients": [], "withoutAllergens": ["MILK"],
                             "allergenConsent": true}
                            """)).hasStatusOk();
            jdbcClient.sql("insert into recipe_rating select :userId, id, true from recipe where title = :title")
                    .param("userId", accountService.getId(user)).param("title", "Przepis " + user.getSubject()).update();
            jdbcClient.sql("insert into saved_plan (user_id, id, plan) values (:userId, gen_random_uuid(), '{\"meals\": [{}]}')")
                    .param("userId", accountService.getId(user)).update();
        }
    }

    @Test
    void deletesOnlyOwnData() {
        long janId = accountService.getId(jan);

        assertThat(mvc.delete().uri("/api/account").with(oidcLogin().oidcUser(ola))).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(accountService.find(ola)).isEmpty();
        assertThat(jdbcClient.sql("select title from recipe").query(String.class).list()).containsExactly("Przepis jan");
        assertThat(count("recipe_ingredient")).isEqualTo(1);
        assertThat(count("recipe_embedding")).isEqualTo(1);
        assertThat(jdbcClient.sql("select user_id from user_preference").query(Long.class).list()).containsExactly(janId);
        assertThat(jdbcClient.sql("select user_id from recipe_rating").query(Long.class).list()).containsExactly(janId);
        assertThat(jdbcClient.sql("select user_id from saved_plan").query(Long.class).list()).containsExactly(janId);
    }

    /** Sesja na innym urządzeniu jeszcze trwa, ale bez konta niczego nie zobaczy. */
    @Test
    void remainingSessionLosesAccess() {
        mvc.delete().uri("/api/account").with(oidcLogin().oidcUser(ola)).exchange();

        assertThat(mvc.get().uri("/api/account").with(oidcLogin().oidcUser(ola))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/preferences").with(oidcLogin().oidcUser(ola))).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.delete().uri("/api/account").with(oidcLogin().oidcUser(ola))).hasStatus(HttpStatus.NO_CONTENT);
    }

    @ParameterizedTest
    @EnumSource(AccountStatus.class)
    void everyoneCanDeleteAccountAndNextLoginWaitsForApproval(AccountStatus status) {
        setStatus(ola, status);

        assertThat(mvc.delete().uri("/api/account").with(oidcLogin().oidcUser(ola))).hasStatus(HttpStatus.NO_CONTENT);
        accountService.signIn(ola);

        assertThat(accountService.find(ola).orElseThrow().status()).isEqualTo(AccountStatus.PENDING);
    }

    private void setStatus(OidcUser user, AccountStatus status) {
        jdbcClient.sql("update app_user set status = :status where subject = :subject")
                .param("status", status.name()).param("subject", user.getSubject()).update();
    }

    private int count(String table) {
        return jdbcClient.sql("select count(*) from " + table).query(Integer.class).single();
    }
}
