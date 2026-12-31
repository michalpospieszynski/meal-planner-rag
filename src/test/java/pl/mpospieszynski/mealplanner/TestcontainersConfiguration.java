package pl.mpospieszynski.mealplanner;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import pl.mpospieszynski.mealplanner.account.AccountService;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    /** Ten sam adres co w {@code src/test/resources/application.properties}. */
    public static final String ADMIN_EMAIL = "admin@example.com";

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer(
                DockerImageName.parse("pgvector/pgvector:0.8.7-pg19").asCompatibleSubstituteFor("postgres"));
    }

    /** Żądania w testach API wysyła zatwierdzony użytkownik. Samo logowanie sprawdza {@code SecurityTests}. */
    @Bean
    MockMvcBuilderCustomizer approvedUser(ObjectProvider<AccountService> accountService) {
        return builder -> {
            OidcUser admin = user("admin", ADMIN_EMAIL, true);
            accountService.getObject().signIn(admin);
            builder.defaultRequest(get("/").with(oidcLogin().oidcUser(admin)).with(csrf()));
        };
    }

    public static OidcUser user(String subject, String email, boolean emailVerified) {
        return new DefaultOidcUser(AuthorityUtils.NO_AUTHORITIES, OidcIdToken.withTokenValue("token")
                .issuer("https://login.example/")
                .subject(subject)
                .claim("name", "Osoba " + subject)
                .claim("email", email)
                .claim("email_verified", emailVerified)
                .build());
    }
}
