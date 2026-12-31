package pl.mpospieszynski.mealplanner.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.postgresql.PostgreSQLContainer;
import pl.mpospieszynski.mealplanner.MealPlannerApplication;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "mealplanner.admin-email=test@localhost")
@ActiveProfiles("local-login")
class LocalLoginTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private Environment environment;

    @Autowired
    private PostgreSQLContainer postgres;

    @Test
    void testUserIsApprovedAndServerIsNotVisibleOutside() {
        MockMvcTester mvc = MockMvcTester.from(context, builder -> builder.apply(springSecurity()).build());

        assertThat(mvc.get().uri("/api/ingredients")).hasStatusOk();
        assertThat(environment.getProperty("server.address")).isEqualTo("127.0.0.1");
    }

    /** Tak jak strona: odsyła w nagłówku token z ciasteczka. Bez {@code csrf()}, bo podmienia ono sprawdzanie tokenu. */
    @Test
    void pageGetsCsrfTokenInCookieAndSendsItBack() {
        MockMvcTester mvc = MockMvcTester.from(context, builder -> builder.apply(springSecurity()).build());
        Cookie token = mvc.get().uri("/").exchange().getResponse().getCookie("XSRF-TOKEN");

        assertThat(token).isNotNull();
        assertThat(token.isHttpOnly()).isFalse();
        MockMvcTester.MockMvcRequestBuilder request = mvc.post().uri("/api/plans")
                .contentType(MediaType.APPLICATION_JSON).content("{}").cookie(token);
        assertThat(request).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(request.header("X-XSRF-TOKEN", token.getValue())).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void cannotBeCombinedWithRealLogin() {
        SpringApplicationBuilder application = new SpringApplicationBuilder(MealPlannerApplication.class)
                .profiles("local-login")
                .properties("spring.main.banner-mode=off");
        String client = "--spring.security.oauth2.client.registration.google.client-";

        assertThatThrownBy(() -> application.run(
                "--server.port=0", client + "id=client", client + "secret=secret",
                "--spring.datasource.url=" + postgres.getJdbcUrl(),
                "--spring.datasource.username=" + postgres.getUsername(),
                "--spring.datasource.password=" + postgres.getPassword()))
                .rootCause().hasMessageContaining("local-login");
    }
}
