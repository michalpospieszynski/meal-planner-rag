package pl.mpospieszynski.mealplanner.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.context.WebApplicationContext;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class AccountAdminApiTests {

    private static final String ACCOUNTS = "/api/admin/accounts";

    private final OidcUser admin =
            TestcontainersConfiguration.user("admin-1", TestcontainersConfiguration.ADMIN_EMAIL, true);
    private final OidcUser ola = TestcontainersConfiguration.user("ola", "ola@example.com", false);

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AccountService accountService;

    @Autowired
    private JdbcClient jdbcClient;

    private MockMvcTester mvc;

    @BeforeEach
    void setUp() {
        jdbcClient.sql("delete from app_user").update();
        mvc = MockMvcTester.from(context, builder -> builder.apply(springSecurity()).build());
        accountService.signIn(ola);
        accountService.signIn(admin);
    }

    @AfterEach
    void deleteAccounts() {
        jdbcClient.sql("delete from app_user").update();
    }

    @Test
    void listsWaitingAccountsFirst() {
        assertThat(mvc.get().uri(ACCOUNTS).with(oidcLogin().oidcUser(admin))).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        [{"name": "Osoba ola", "email": "ola@example.com", "emailVerified": false, "status": "PENDING"},
                         {"name": "Osoba admin-1", "emailVerified": true, "status": "APPROVED"}]
                        """);
        assertThat(mvc.get().uri("/api/account").with(oidcLogin().oidcUser(admin)))
                .bodyJson().extractingPath("$.admin").isEqualTo(true);
    }

    @Test
    void deletingAccountRequiresLoginAndCsrfToken() {
        assertThat(mvc.delete().uri("/api/account").with(csrf())).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.delete().uri("/api/account").with(oidcLogin().oidcUser(ola))).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(accountService.find(ola)).isPresent();
    }

    @Test
    void approvesAndRevokesAccess() {
        assertThat(accessStatus()).isEqualTo(403);

        assertThat(change(admin, id(ola), "APPROVED")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(accessStatus()).isEqualTo(200);

        assertThat(change(admin, id(ola), "REJECTED")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(accessStatus()).isEqualTo(403);
    }

    /** Zatwierdzone konto to nadal nie administrator, więc nikt nie zatwierdzi sam siebie ani znajomych. */
    @ParameterizedTest
    @ValueSource(strings = {"PENDING", "APPROVED", "REJECTED"})
    void othersHaveNoAccess(String status) {
        jdbcClient.sql("update app_user set status = :status where subject = 'ola'").param("status", status).update();

        assertThat(mvc.get().uri(ACCOUNTS).with(oidcLogin().oidcUser(ola))).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(change(ola, id(ola), "APPROVED")).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(accountService.find(ola).orElseThrow().status()).hasToString(status);
        assertThat(mvc.get().uri(ACCOUNTS)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    /** Cudzy adres administratora bez potwierdzenia nie daje uprawnień, nawet gdy ktoś zatwierdzi takie konto. */
    @Test
    void unverifiedAdminEmailIsNotAdmin() {
        OidcUser impostor =
                TestcontainersConfiguration.user("impostor", TestcontainersConfiguration.ADMIN_EMAIL, false);
        accountService.signIn(impostor);
        change(admin, id(impostor), "APPROVED").exchange();

        assertThat(mvc.get().uri(ACCOUNTS).with(oidcLogin().oidcUser(impostor))).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void rejectsOwnUnknownAndInvalidChanges() {
        assertThat(change(admin, id(admin), "REJECTED")).hasStatus(HttpStatus.CONFLICT);
        assertThat(change(admin, -1, "APPROVED")).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(change(admin, id(ola), "ADMIN")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.put().uri(ACCOUNTS + "/{id}/status", id(ola)).with(oidcLogin().oidcUser(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{}")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(accountService.isAdmin(admin)).isTrue();
    }

    private MockMvcTester.MockMvcRequestBuilder change(OidcUser user, long id, String status) {
        return mvc.put().uri(ACCOUNTS + "/{id}/status", id).with(oidcLogin().oidcUser(user)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"" + status + "\"}");
    }

    private int accessStatus() {
        return mvc.get().uri("/api/ingredients").with(oidcLogin().oidcUser(ola)).exchange().getResponse().getStatus();
    }

    private long id(OidcUser user) {
        return accountService.find(user).orElseThrow().id();
    }
}
