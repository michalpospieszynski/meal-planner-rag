package pl.mpospieszynski.mealplanner.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.OidcLoginRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.context.WebApplicationContext;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;

/** Sprawdza blokadę bez domyślnego użytkownika innych testów. Adresy dostawcy są zmyślone, nic się z nimi nie łączy. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "spring.security.oauth2.client.registration.auth0.client-id=client",
        "spring.security.oauth2.client.registration.auth0.client-secret=secret",
        "spring.security.oauth2.client.registration.auth0.scope=openid,profile,email",
        "spring.security.oauth2.client.registration.auth0.authorization-grant-type=authorization_code",
        "spring.security.oauth2.client.registration.auth0.redirect-uri={baseUrl}/login/oauth2/code/{registrationId}",
        "spring.security.oauth2.client.provider.auth0.authorization-uri=https://login.example/authorize",
        "spring.security.oauth2.client.provider.auth0.token-uri=https://login.example/token",
        "spring.security.oauth2.client.provider.auth0.jwk-set-uri=https://login.example/keys"})
class SecurityTests {

    private static final String ACCOUNT = "/api/account";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AccountService accountService;

    @Autowired
    private JdbcClient jdbcClient;

    @MockitoBean
    private AccountNotifier accountNotifier;

    private MockMvcTester mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcTester.from(context, builder -> builder.apply(springSecurity()).build());
    }

    @AfterEach
    void deleteAccounts() {
        jdbcClient.sql("delete from app_user").update();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/index.html", "/privacy.html", "/app.js", "/app.css",
            "/manifest.json", "/icons/icon-192.png", "/icons/icon-512.png", "/actuator/health"})
    void startPageIsPublic(String path) {
        assertThat(mvc.get().uri(path)).hasStatusOk();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/privacy.html", ACCOUNT})
    void browserRunsOnlyOurScripts(String path) {
        assertThat(mvc.get().uri(path)).headers().hasHeaderSatisfying("Content-Security-Policy", values ->
                assertThat(values).singleElement().asString()
                        .contains("default-src 'self'").doesNotContain("unsafe-inline", "unsafe-eval", "*"));
    }

    /** Nieznany adres też jest zamknięty, więc nowy endpoint nie będzie publiczny przez przeoczenie. */
    @ParameterizedTest
    @ValueSource(strings = {ACCOUNT, "/api/ingredients", "/api/recipes/search?query=zupa", "/api/recipes/1", "/actuator", "/nowy"})
    void everythingElseRequiresLogin(String path) {
        assertThat(mvc.get().uri(path)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.post().uri("/api/plans").with(csrf())).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void newAccountWaitsForApproval() {
        OidcUser user = TestcontainersConfiguration.user("1", "ola@example.com", true);
        accountService.signIn(user);

        assertThat(mvc.get().uri(ACCOUNT).with(login(user))).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"name": "Osoba 1", "email": "ola@example.com", "status": "PENDING", "admin": false}
                """);
        assertThat(mvc.get().uri("/api/ingredients").with(login(user))).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.post().uri("/api/plans").with(login(user)).with(csrf())).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void administratorHearsOnlyAboutNewWaitingAccounts() {
        OidcUser user = TestcontainersConfiguration.user("1", "ola@example.com", true);
        accountService.signIn(user);
        accountService.signIn(user);
        accountService.signIn(TestcontainersConfiguration.user("2", TestcontainersConfiguration.ADMIN_EMAIL, true));

        verify(accountNotifier).accountIsWaiting("Osoba 1", "ola@example.com", true);
        verifyNoMoreInteractions(accountNotifier);
    }

    /** Ta sama sesja: status sprawdzamy przy każdym żądaniu, a ponowne logowanie go nie zmienia. */
    @Test
    void changedStatusWorksImmediatelyAndSurvivesNextLogin() {
        OidcUser user = TestcontainersConfiguration.user("1", "ola@example.com", true);
        accountService.signIn(user);

        setStatus("APPROVED");
        accountService.signIn(user);
        assertThat(mvc.get().uri("/api/ingredients").with(login(user))).hasStatusOk();

        setStatus("REJECTED");
        accountService.signIn(user);
        assertThat(mvc.get().uri("/api/ingredients").with(login(user))).hasStatus(HttpStatus.FORBIDDEN);
    }

    /** Składnika o id -1 nie ma, więc administrator przechodzi blokadę i dostaje 404 albo pustą listę. */
    @ParameterizedTest
    @CsvSource({"PUT, /api/ingredients/-1/allergens, []", "PUT, /api/ingredients/-1/possible-allergens, []",
            "PUT, /api/ingredients/-1/food-groups, []", "PUT, /api/ingredients/-1/aliases/ser,",
            "GET, /api/ingredients/recognitions,", "POST, /api/ingredients/-1/recognition,",
            "PUT, /api/ingredients/-1/recognition/separate,"})
    void onlyAdminChangesSharedIngredients(HttpMethod method, String path, String body) {
        OidcUser user = TestcontainersConfiguration.user("1", "ola@example.com", true);
        accountService.signIn(user);
        setStatus("APPROVED");
        OidcUser admin = TestcontainersConfiguration.user("2", TestcontainersConfiguration.ADMIN_EMAIL, true);
        accountService.signIn(admin);

        assertThat(send(method, path, body, user)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(send(method, path, body, admin))
                .hasStatus(method == HttpMethod.GET ? HttpStatus.OK : HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/ingredients").with(login(user))).hasStatusOk();
    }

    /** Przy rejestracji hasłem każdy może wpisać adres administratora, dlatego liczy się tylko potwierdzony. */
    @ParameterizedTest
    @CsvSource({"admin@example.com, true, APPROVED", "ADMIN@example.com, true, APPROVED",
            "admin@example.com, false, PENDING", "admin@example.com.pl, true, PENDING", ", true, PENDING"})
    void onlyVerifiedAdminEmailIsApprovedAtOnce(String email, boolean verified, AccountStatus expected) {
        OidcUser user = TestcontainersConfiguration.user("1", email, verified);

        accountService.signIn(user);

        assertThat(accountService.find(user).orElseThrow().status()).isEqualTo(expected);
    }

    /** Ten sam adres u innego dostawcy lub z hasłem to inne konto, więc nie przejmuje zatwierdzenia. */
    @Test
    void sameEmailDoesNotShareApproval() {
        accountService.signIn(TestcontainersConfiguration.user("google-oauth2|1", "ola@example.com", true));
        setStatus("APPROVED");
        OidcUser other = TestcontainersConfiguration.user("auth0|2", "ola@example.com", false);
        accountService.signIn(other);

        assertThat(mvc.get().uri("/api/ingredients").with(login(other))).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void changesRequireCsrfToken() {
        OidcUser admin = TestcontainersConfiguration.user("1", TestcontainersConfiguration.ADMIN_EMAIL, true);
        accountService.signIn(admin);

        assertThat(post(admin)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(admin).with(csrf())).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void loginAndLogoutGoThroughProvider() {
        assertThat(mvc.get().uri("/oauth2/authorization/auth0")).hasStatus(HttpStatus.FOUND)
                .headers().hasHeaderSatisfying("Location", location -> assertThat(location.getFirst())
                        .startsWith("https://login.example/authorize?response_type=code&client_id=client")
                        .contains("scope=openid%20profile%20email", "state=", "nonce=",
                                "redirect_uri=http://localhost/login/oauth2/code/auth0"));
        assertThat(mvc.get().uri("/login/oauth2/code/auth0?code=1&state=obcy")).hasRedirectedUrl("/?login=failed");
        assertThat(mvc.post().uri("/logout").with(csrf())).hasStatus(HttpStatus.FOUND);
    }

    private MockMvcTester.MockMvcRequestBuilder send(HttpMethod method, String path, String body, OidcUser user) {
        return mvc.method(method).uri(path).with(login(user)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body == null ? "" : body);
    }

    private MockMvcTester.MockMvcRequestBuilder post(OidcUser user) {
        return mvc.post().uri("/api/plans").with(login(user)).contentType(MediaType.APPLICATION_JSON).content("{}");
    }

    private static OidcLoginRequestPostProcessor login(OidcUser user) {
        return oidcLogin().oidcUser(user);
    }

    private void setStatus(String status) {
        jdbcClient.sql("update app_user set status = :status").param("status", status).update();
    }
}
