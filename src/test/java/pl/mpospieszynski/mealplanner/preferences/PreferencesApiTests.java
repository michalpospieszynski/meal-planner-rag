package pl.mpospieszynski.mealplanner.preferences;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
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
class PreferencesApiTests {

    private static final String EMPTY = """
            {"people": null, "energyKcal": [], "diet": null, "withoutGroups": [], "withoutIngredients": [], "withoutAllergens": [],
             "allergenConsent": false}
            """;
    private static final String FULL = """
            {"people": 2, "diet": "VEGETARIAN", "withoutGroups": ["HONEY"], "withoutIngredients": ["koperek"],
             "withoutAllergens": ["MILK", "NUTS"], "allergenConsent": true}
            """;

    private final OidcUser ola = TestcontainersConfiguration.user("ola", "ola@example.com", true);
    private final OidcUser jan = TestcontainersConfiguration.user("jan", "jan@example.com", true);

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private AccountService accountService;

    @Autowired
    private JdbcClient jdbcClient;

    @BeforeEach
    void setUp() {
        accountService.signIn(ola);
        accountService.signIn(jan);
        jdbcClient.sql("update app_user set status = 'APPROVED'").update();
        jdbcClient.sql("insert into ingredient (name) values ('koperek')").update();
        jdbcClient.sql("""
                insert into ingredient_alias (name, ingredient_id) select 'koper', id from ingredient where name = 'koperek'
                """).update();
    }

    @Test
    void savesPreferencesOnlyForTheirOwner() {
        assertThat(get(ola)).hasStatusOk().bodyJson().isStrictlyEqualTo(EMPTY);

        assertThat(put(ola, FULL.replace("koperek", "Koper"))).hasStatusOk().bodyJson().isLenientlyEqualTo(FULL);

        assertThat(get(ola)).bodyJson().isLenientlyEqualTo(FULL);
        assertThat(get(jan)).bodyJson().isStrictlyEqualTo(EMPTY);
    }

    @Test
    void withdrawnConsentDeletesAllergens() {
        put(ola, FULL);
        OffsetDateTime given = consentDate();
        put(ola, FULL.replace("\"people\": 2", "\"people\": 3"));
        assertThat(consentDate()).isEqualTo(given);

        assertThat(put(ola, EMPTY)).hasStatusOk();

        assertThat(consentDate()).isNull();
        assertThat(jdbcClient.sql("select cardinality(without_allergens) from user_preference")
                .query(Integer.class).single()).isZero();
    }

    @Test
    void allergensRequireConsent() {
        assertThat(put(ola, FULL.replace("true", "false"))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(ola)).bodyJson().isStrictlyEqualTo(EMPTY);

        assertThatThrownBy(() -> jdbcClient.sql("""
                insert into user_preference (user_id, without_groups, without_ingredients, without_allergens)
                values (:userId, '{}', '{}', '{MILK}')
                """).param("userId", accountService.getId(ola)).update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    /** Literówka i nieznany składnik to błąd, a nie ciche pominięcie wykluczenia. */
    @ParameterizedTest
    @ValueSource(strings = {"withoutAllergens:withoutAlergens", "koperek:smoczy owoc", "MILK:MLEKO", "2:0", "2:21"})
    void rejectsInvalidPreferences(String change) {
        String[] parts = change.split(":");

        assertThat(put(ola, FULL.replace(parts[0], parts[1]))).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"[1700, null]|[1700, null]", "[null, null]|[]", "null|[]"})
    void savesEnergyOfEachPerson(String sent, String saved) {
        assertThat(put(ola, withEnergy(sent))).hasStatusOk();

        assertThat(get(ola)).bodyJson().extractingPath("$").convertTo(Preferences.class)
                .extracting(Preferences::energyKcal).hasToString(saved);
    }

    /** Liczba celów musi zgadzać się z liczbą osób, a cel mieścić się w zakresie, który przyjmuje plan. */
    @ParameterizedTest
    @ValueSource(strings = {"[1700]", "[1700, 2500, 2000]", "[999, 2500]", "[1700, 5001]"})
    void rejectsInvalidEnergy(String energy) {
        assertThat(put(ola, withEnergy(energy))).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void energyRequiresPeople() {
        assertThat(put(ola, EMPTY.replace("\"energyKcal\": []", "\"energyKcal\": [1700]")))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    private static String withEnergy(String energy) {
        return FULL.replace("\"people\": 2,", "\"people\": 2, \"energyKcal\": " + energy + ",");
    }

    @Test
    void preferencesDisappearWithAccount() {
        put(ola, FULL);

        jdbcClient.sql("delete from app_user where id = :id").param("id", accountService.getId(ola)).update();

        assertThat(jdbcClient.sql("select count(*) from user_preference").query(Integer.class).single()).isZero();
    }

    private OffsetDateTime consentDate() {
        return jdbcClient.sql("select allergen_consent_at from user_preference")
                .query((row, rowNumber) -> row.getObject(1, OffsetDateTime.class)).list().getFirst();
    }

    private MvcTestResult get(OidcUser user) {
        return mvc.get().uri("/api/preferences").with(oidcLogin().oidcUser(user)).exchange();
    }

    private MvcTestResult put(OidcUser user, String body) {
        return mvc.put().uri("/api/preferences").with(oidcLogin().oidcUser(user))
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }
}
