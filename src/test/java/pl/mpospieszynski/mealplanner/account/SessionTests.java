package pl.mpospieszynski.mealplanner.account;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;

/** Sesja zapisana wprost w bazie to ten sam przypadek co sesja sprzed ponownego uruchomienia: aplikacja jej nie pamięta. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class SessionTests {

    @Autowired
    private SessionRepository<? extends Session> sessions;

    @Autowired
    private AccountService accountService;

    @Autowired
    private JdbcClient jdbcClient;

    @Value("${local.server.port}")
    private int port;

    @AfterEach
    void deleteAll() {
        jdbcClient.sql("delete from spring_session").update();
        jdbcClient.sql("delete from app_user").update();
    }

    @Test
    void loginIsReadFromDatabase() throws Exception {
        String id = saveLogin(sessions);

        HttpResponse<String> response = getAccount(id);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("Ola");
    }

    @Test
    void unreadableSessionMeansLoggingInAgain() throws Exception {
        String id = saveLogin(sessions);
        jdbcClient.sql("update spring_session_attributes set attribute_bytes = 'zepsute'::bytea").update();

        assertThat(getAccount(id).statusCode()).isEqualTo(401);
    }

    /** Inaczej każde wejście robota na stronę dopisywałoby wiersze do bazy. */
    @Test
    void visitorWithoutLoginDoesNotCreateSession() throws Exception {
        assertThat(getAccount("nieznana").statusCode()).isEqualTo(401);

        assertThat(jdbcClient.sql("select count(*) from spring_session").query(Integer.class).single()).isZero();
    }

    private <S extends Session> String saveLogin(SessionRepository<S> repository) {
        OidcIdToken token = OidcIdToken.withTokenValue("token")
                .issuer("https://login.example.com/").subject("ola").claim("name", "Ola")
                .claim("email", "ola@example.com").claim("email_verified", true)
                .expiresAt(Instant.now().plusSeconds(60)).build();
        OidcUser user = new DefaultOidcUser(AuthorityUtils.NO_AUTHORITIES, token);
        accountService.signIn(user);
        S session = repository.createSession();
        session.setAttribute("SPRING_SECURITY_CONTEXT",
                new SecurityContextImpl(new OAuth2AuthenticationToken(user, user.getAuthorities(), "auth0")));
        repository.save(session);
        return session.getId();
    }

    private HttpResponse<String> getAccount(String sessionId) throws IOException, InterruptedException {
        String cookie = Base64.getEncoder().encodeToString(sessionId.getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/account"))
                .header("Cookie", "SESSION=" + cookie).build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}
