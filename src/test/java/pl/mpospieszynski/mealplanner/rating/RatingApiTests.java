package pl.mpospieszynski.mealplanner.rating;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;
import pl.mpospieszynski.mealplanner.account.AccountService;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RatingApiTests {

    private final OidcUser ola = TestcontainersConfiguration.user("ola", "ola@example.com", true);
    private final OidcUser jan = TestcontainersConfiguration.user("jan", "jan@example.com", true);

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private AccountService accountService;

    @Autowired
    private JdbcClient jdbcClient;

    private long soup;

    @BeforeEach
    void setUp() {
        accountService.signIn(ola);
        accountService.signIn(jan);
        jdbcClient.sql("update app_user set status = 'APPROVED'").update();
        soup = addRecipe("Zupa", null);
    }

    @Test
    void savesChangesAndDeletesRatingOnlyForItsOwner() {
        assertThat(rate(ola, soup, "{\"liked\": true}")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(rate(jan, soup, "{\"liked\": true}")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(rate(ola, soup, "{\"liked\": false}")).hasStatus(HttpStatus.NO_CONTENT);

        assertRatings(ola, "[{\"recipeId\": %d, \"title\": \"Zupa\", \"liked\": false}]".formatted(soup));
        assertRatings(jan, "[{\"recipeId\": %d, \"title\": \"Zupa\", \"liked\": true}]".formatted(soup));

        assertThat(mvc.delete().uri("/api/ratings/{id}", soup).with(oidcLogin().oidcUser(ola)))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertRatings(ola, "[]");
        assertRatings(jan, "[{\"recipeId\": %d, \"title\": \"Zupa\", \"liked\": true}]".formatted(soup));
    }

    @Test
    void someoneElsesRecipeLooksLikeMissingOne() {
        long own = addRecipe("Tajna zupa", accountService.getId(ola));

        assertThat(rate(ola, own, "{\"liked\": true}")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(rate(jan, own, "{\"liked\": true}")).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(rate(jan, -1, "{\"liked\": true}")).hasStatus(HttpStatus.NOT_FOUND);
        assertRatings(jan, "[]");
    }

    @Test
    void ratingMustSayWhetherDishIsLiked() {
        assertThat(rate(ola, soup, "{}")).hasStatus(HttpStatus.BAD_REQUEST);
        assertRatings(ola, "[]");
    }

    private void assertRatings(OidcUser user, String expected) {
        assertThat(mvc.get().uri("/api/ratings").with(oidcLogin().oidcUser(user)))
                .hasStatusOk().bodyJson().isStrictlyEqualTo(expected);
    }

    private MvcTestResult rate(OidcUser user, long recipeId, String body) {
        return mvc.put().uri("/api/ratings/{id}", recipeId).with(oidcLogin().oidcUser(user))
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private long addRecipe(String title, Long ownerId) {
        return jdbcClient.sql("""
                        insert into recipe (title, owner_id, instructions, total_time_minutes, servings, meal_types)
                        values (:title, :ownerId, 'Ugotuj.', 20, 2, '{LUNCH}')
                        returning id
                        """)
                .param("title", title)
                .param("ownerId", ownerId)
                .query(Long.class)
                .single();
    }
}
