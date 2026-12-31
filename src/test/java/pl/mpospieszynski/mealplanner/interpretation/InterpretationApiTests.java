package pl.mpospieszynski.mealplanner.interpretation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;
import pl.mpospieszynski.mealplanner.catalog.Diet;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.interpretation.RequestReader.Reading;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Model jest podstawiony, więc testy sprawdzają, co z jego odczytem robi kod. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class InterpretationApiTests {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private JsonMapper jsonMapper;

    @MockitoBean
    private RequestReader requestReader;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @BeforeEach
    void addIngredients() {
        jdbcClient.sql("""
                insert into ingredient (name) values
                    ('koperek'), ('pierś z kurczaka'), ('mleko kokosowe'), ('kapusta biała'), ('kapusta kiszona')
                """).update();
        jdbcClient.sql("""
                insert into ingredient_alias (name, ingredient_id) select 'koper', id from ingredient where name = 'koperek'
                """).update();
    }

    @Test
    void returnsRequestReadyForPlanning() {
        given(embeddingModel.embed(anyString())).willReturn(new float[1024]);
        given(requestReader.read(anyString())).willReturn(
                new Reading("zupy", 3, 2, List.of(MealType.LUNCH), 30, Diet.VEGETARIAN, List.of("koperku", "soi")));

        MvcTestResult result = interpret("Wegetariańskie zupy na obiad na 3 dni dla 2 osób, do 30 minut, bez koperku i soi");

        assertThat(result).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {
                  "request": {
                    "query": "zupy", "days": 3, "people": 2, "meals": ["LUNCH"], "maxTimeMinutes": 30, "diet": "VEGETARIAN",
                    "withoutAllergens": ["SOYBEANS"], "withoutGroups": [], "withoutIngredients": ["koperek"],
                    "targets": []
                  },
                  "questions": [],
                  "usedPreferences": false
                }
                """);
        // 422 zamiast 400: prośba jest poprawna, tylko w pustej bazie nie ma przepisów.
        String request = json(result).get("request").toString();
        assertThat(mvc.post().uri("/api/plans").contentType(MediaType.APPLICATION_JSON).content(request))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    /** Preferencje dodaje kod po odczycie, więc model dostaje samą prośbę. */
    @Test
    void addsSavedPreferences() {
        savePreferences("""
                {"people": 2, "diet": "VEGETARIAN", "withoutGroups": ["HONEY"], "withoutIngredients": ["koper"],
                 "withoutAllergens": ["MILK"], "allergenConsent": true}
                """);
        modelReads(new Reading("zupy", 3, null, List.of(MealType.LUNCH), null, null, List.of("soi")));

        assertThat(interpret("Zupy na 3 dni bez soi, po 2000 kcal")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {
                  "request": {
                    "people": 2, "diet": "VEGETARIAN", "withoutAllergens": ["MILK", "SOYBEANS"], "withoutGroups": ["HONEY"],
                    "withoutIngredients": ["koperek"], "targets": [{"energyKcal": 2000}, {"energyKcal": 2000}]
                  },
                  "questions": [], "usedPreferences": true
                }
                """);
        then(requestReader).should().read("Zupy na 3 dni bez soi, po 2000 kcal");
    }

    /** Liczba osób z prośby wygrywa, a z dwóch diet zostaje ostrzejsza. */
    @ParameterizedTest
    @CsvSource({"VEGAN, VEGETARIAN, VEGAN", "VEGETARIAN, VEGAN, VEGAN", "VEGAN, , VEGAN", "VEGETARIAN, VEGETARIAN, VEGETARIAN"})
    void requestAndPreferencesAreCombined(String saved, Diet requested, String expected) {
        savePreferences("""
                {"people": 2, "diet": "%s", "withoutGroups": [], "withoutIngredients": [], "withoutAllergens": [],
                 "allergenConsent": false}
                """.formatted(saved));
        modelReads(new Reading("zupy", 3, 4, List.of(), null, requested, List.of()));

        JsonNode request = json(interpret("Zupy na 3 dni dla 4 osób")).get("request");

        assertThat(request.get("people").asInt()).isEqualTo(4);
        assertThat(request.get("diet").asString()).isEqualTo(expected);
    }

    /** Kalorie z prośby wygrywają, a zapisane działają tylko przy tej samej liczbie osób. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Zupy na 3 dni                       |   | [{\"energyKcal\":1700},null] | true",
            "Zupy na 3 dni dla 2 osób            | 2 | [{\"energyKcal\":1700},null] | true",
            "Zupy na 3 dni dla 2 osób, 2000 kcal | 2 | [{\"energyKcal\":2000},{\"energyKcal\":2000}] | false",
            "Zupy na 3 dni dla 2 osób, 900 kcal  | 2 | [] | false",
            "Zupy na 3 dni dla 4 osób            | 4 | [] | false"})
    void usesSavedEnergy(String text, Integer people, String expected, boolean used) {
        savePreferences("""
                {"people": 2, "energyKcal": [1700, null], "diet": null, "withoutGroups": [], "withoutIngredients": [],
                 "withoutAllergens": [], "allergenConsent": false}
                """);
        modelReads(new Reading("zupy", 3, people, List.of(), null, null, List.of()));

        JsonNode body = json(interpret(text));

        assertThat(body.get("request").get("targets").toString()).isEqualTo(expected);
        assertThat(body.get("usedPreferences").asBoolean()).isEqualTo(used);
    }

    private void savePreferences(String preferences) {
        assertThat(mvc.put().uri("/api/preferences").contentType(MediaType.APPLICATION_JSON).content(preferences))
                .hasStatusOk();
    }

    @Test
    void asksForMissingDaysAndPeople() {
        modelReads(new Reading("", null, 50, List.of(), null, null, List.of()));

        JsonNode body = json(interpret("Ułóż mi plan"));

        assertThat(body.get("questions").findValuesAsString("topic")).containsExactly("DAYS", "PEOPLE");
        assertThat(body.get("request").get("people").isNull()).isTrue();
        assertThat(body.get("request").get("meals").size()).isEqualTo(3);
        assertThat(body.get("request").get("query").asString()).isEqualTo("domowe jedzenie");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            plan na tydzień dla dwóch osób, 1700kcal oraz 2500kcal | 2 | 1700,2500
            dla 2 osób po 1700 i 2500 kcal                         | 2 | 1700,2500
            dla 2 osób, 1 700 kcal / 2 500 kcal                    | 2 | 1700,2500
            dla 2 osób po 2000 kcal                                | 2 | 2000,2000
            2000 kalorii dziennie dla jednej osoby                 | 1 | 2000
            """)
    void readsEnergyTargetOfEveryPerson(String text, int people, String expected) {
        modelReads(new Reading("", 3, people, List.of(), null, null, List.of()));

        JsonNode body = json(interpret(text));

        assertThat(String.join(",", body.get("request").get("targets").findValuesAsString("energyKcal")))
                .isEqualTo(expected);
        assertThat(body.get("questions").size()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "brak", "Brak"})
    void missingWishBecomesDefaultQuery(String query) {
        modelReads(new Reading(query, 3, 2, List.of(), null, null, List.of()));

        assertThat(json(interpret("Plan na 3 dni dla 2 osób")).get("request").get("query").asString())
                .isEqualTo("domowe jedzenie");
    }

    @Test
    void asksWhenNumberOfMealsDiffersFromReadMeals() {
        modelReads(new Reading("", 3, 2, List.of(), null, null, List.of()));

        JsonNode body = json(interpret("Dwa posiłki dziennie na 3 dni dla 2 osób"));

        assertThat(body.get("questions").findValuesAsString("topic")).containsExactly("MEALS");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "dla 3 osób, 1700 kcal i 2500 kcal",
            "dla 3 osób, pierwsza 1700 kcal, pozostałe 2500",
            "dla 3 osób, obiad do 600 kcal",
            "dla 3 osób, mało kalorii"})
    void asksAboutUnclearEnergyTargets(String text) {
        modelReads(new Reading("", 3, 3, List.of(), null, null, List.of()));

        JsonNode body = json(interpret(text));

        assertThat(body.get("questions").findValuesAsString("topic")).containsExactly("TARGETS");
        assertThat(body.get("request").get("targets").size()).isZero();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            uczulenie na orzechy          | orzechy          | ["NUTS"]                    | []          | []
            bez orzeszków ziemnych        | orzeszków ziemnych | ["PEANUTS"]               | []          | []
            alergia na białka mleka       | białka mleka     | ["MILK"]                    | []          | []
            mam celiakię                  | celiakia         | ["GLUTEN"]                  | []          | []
            bez jajek                     | bez jajek        | ["EGGS"]                    | ["EGGS"]    | []
            bez soi i selera              | soi i selera     | ["SOYBEANS", "CELERY"]      | []          | []
            bez owoców morza              | owoce morza      | ["CRUSTACEANS", "MOLLUSCS"] | ["SEAFOOD"] | []
            bez mięsa                     | mięso            | []                          | ["MEAT"]    | []
            bez kurczaka                  | kurczaka         | []                          | []          | ["pierś z kurczaka"]
            nie lubię kapusty             | kapusta          | []                          | []          | ["kapusta biała", "kapusta kiszona"]
            """)
    void mapsUserWordsToExclusions(String text, String exclusion, String allergens, String groups, String ingredients) {
        modelReads(exclusions(exclusion));

        JsonNode request = json(interpret(text)).get("request");

        assertThat(request.get("withoutAllergens")).isEqualTo(jsonMapper.readTree(allergens));
        assertThat(request.get("withoutGroups")).isEqualTo(jsonMapper.readTree(groups));
        assertThat(request.get("withoutIngredients")).isEqualTo(jsonMapper.readTree(ingredients));
    }

    @Test
    void coconutMilkIsIngredientAndNotMilk() {
        modelReads(exclusions("mleka kokosowego"));

        JsonNode request = json(interpret("Bez mleka kokosowego")).get("request");

        assertThat(request.get("withoutIngredients").toString()).isEqualTo("[\"mleko kokosowe\"]");
        assertThat(request.get("withoutAllergens").size()).isZero();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            Obiady bez kolendry                    | kolendry  | kolendry
            Córka jest uczulona na soję            | soczewica | soja
            Nie możemy jeść soi                    |           | soja
            Mam alergię na orzeszki ziemne         | orzechy   | orzeszki ziemne
            """)
    void asksInsteadOfGuessing(String text, String exclusion, String asked) {
        modelReads(exclusion == null ? exclusions() : exclusions(exclusion));

        JsonNode body = json(interpret(text));

        assertThat(body.get("questions").findValuesAsString("text")).anySatisfy(question ->
                assertThat(question).contains("„" + asked + "”"));
        assertThat(body.get("request").get("withoutAllergens").size()).isZero();
        assertThat(body.get("request").get("withoutIngredients").size()).isZero();
    }

    @Test
    void doesNotAskAboutFoodUserWants() {
        modelReads(new Reading("coś z rybą", 1, 2, List.of(), null, null, List.of()));

        assertThat(json(interpret("Coś z rybą na jutro dla 2 osób")).get("questions").size()).isZero();
    }

    @Test
    void asksAboutAllergenThatModelPutIntoQuery() {
        modelReads(new Reading("obiady bez soi", 1, 2, List.of(), null, null, List.of()));

        assertThat(json(interpret("Obiady bez soi")).get("questions").findValuesAsString("topic"))
                .containsExactly("EXCLUSIONS");
    }

    @Test
    void asksAboutMissedDiet() {
        modelReads(exclusions());

        assertThat(json(interpret("Jestem weganką")).get("questions").findValuesAsString("topic")).containsExactly("DIET");
    }

    @Test
    void rejectsEmptyTextAndReportsModelFailure() {
        assertThat(interpret(" ")).hasStatus(HttpStatus.BAD_REQUEST);

        given(requestReader.read(anyString())).willThrow(new NonTransientAiException("brak modelu"));
        assertThat(interpret("Obiad")).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
    }

    private static Reading exclusions(String... exclusions) {
        return new Reading("", 1, 2, List.of(), null, null, List.of(exclusions));
    }

    private void modelReads(Reading reading) {
        given(requestReader.read(anyString())).willReturn(reading);
    }

    private MvcTestResult interpret(String text) {
        return mvc.post().uri("/api/plan-requests")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.createObjectNode().put("text", text).toString())
                .exchange();
    }

    private JsonNode json(MvcTestResult result) {
        assertThat(result).hasStatusOk();
        return jsonMapper.readTree(result.getResponse().getContentAsByteArray());
    }
}
