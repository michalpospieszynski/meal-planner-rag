package pl.mpospieszynski.mealplanner.extraction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.extraction.RecipeReader.Item;
import pl.mpospieszynski.mealplanner.extraction.RecipeReader.Reading;
import tools.jackson.databind.json.JsonMapper;

/** Model jest podstawiony, więc testy sprawdzają, co z jego odczytem robi kod. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RecipeDraftApiTests {

    private static final String TEXT = """
            Omlet
            Czas: 10 minut, porcje: 1
            2 jajka
            1 łyżka mleka
            sól
            Wymieszaj jajka z mlekiem i usmaż.
            """;
    private static final String STEPS = "Wymieszaj jajka z mlekiem i usmaż.";

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private JsonMapper jsonMapper;

    @MockitoBean
    private RecipeReader recipeReader;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @BeforeEach
    void addIngredients() {
        jdbcClient.sql("insert into ingredient (name) values ('jajko'), ('mleko'), ('sól'), ('woda')").update();
        jdbcClient.sql("""
                insert into ingredient_alias (name, ingredient_id) select 'jajka', id from ingredient where name = 'jajko'
                """).update();
    }

    @Test
    void returnsDraftWithQuestionAboutMissingAmountAndSavesNothing() {
        modelReads("Omlet", List.of("10 minut"), "porcje: 1",
                List.of(new Item("jajka", "2"), new Item("mleko", "1 łyżka"), new Item("sól", null)), STEPS);

        assertThat(extract(TEXT)).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {
                  "title": "Omlet", "instructions": "Wymieszaj jajka z mlekiem i usmaż.",
                  "totalTimeMinutes": 10, "servings": 1, "mealTypes": ["BREAKFAST"],
                  "ingredients": [
                    {"name": "jajka", "amount": 2, "unit": "PIECE", "text": "2", "estimated": false},
                    {"name": "mleko", "amount": 15, "unit": "MILLILITRE", "text": "1 łyżka", "estimated": true},
                    {"name": "sól", "amount": null, "unit": null, "text": null, "estimated": false}
                  ],
                  "questions": [{"topic": "INGREDIENTS", "text": "Ile potrzeba: „sól”?"}]
                }
                """);
        assertThat(jdbcClient.sql("select count(*) from recipe").query(Integer.class).single()).isZero();
    }

    /** Wartości, których nie ma w tekście, nie trafiają do przepisu. */
    @Test
    void rejectsInventedValues() {
        modelReads("Omlet", List.of("25 minut"), "4 porcje",
                List.of(new Item("jajka", "3"), new Item("mleko", "1 łyżka"), new Item("sól", null),
                        new Item("szynka", "50 g")),
                "Podgrzej piekarnik do 180 stopni i zapiecz szynkę.");

        assertThat(extract(TEXT)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {
                  "totalTimeMinutes": null, "servings": null,
                  "ingredients": [{"name": "jajka", "amount": null}, {"name": "mleko", "amount": 15},
                                  {"name": "sól", "amount": null}, {"name": "szynka", "amount": null}],
                  "questions": [
                    {"topic": "TIME"}, {"topic": "SERVINGS"},
                    {"topic": "INGREDIENTS", "text": "Ile potrzeba: „jajka”?"},
                    {"topic": "INGREDIENTS", "text": "Ile potrzeba: „sól”?"},
                    {"topic": "INGREDIENTS", "text": "Czy przepis zawiera „szynka”? Nie widzę tego w tekście."},
                    {"topic": "INGREDIENTS", "text": "Ile potrzeba: „szynka”?"},
                    {"topic": "INSTRUCTIONS"}
                  ]
                }
                """);
    }

    /** Pominięte mleko to pominięty alergen. */
    @Test
    void asksAboutIngredientMissedByModel() {
        modelReads("Omlet", List.of("10 minut"), "1", List.of(new Item("jajka", "2"), new Item("sól", null)), STEPS);

        assertThat(extract(TEXT)).hasStatusOk().bodyJson().extractingPath("$.questions[*].text").asArray()
                .contains("Czy potrzebny jest składnik „mleko”? Jest o nim mowa w tekście.")
                .noneMatch(text -> text.toString().contains("jajko"));
    }

    @Test
    void asksAboutEverythingWhenTextHasNoRecipe() {
        given(recipeReader.read(anyString())).willReturn(new Reading(null, null, null, null, null, null));

        assertThat(extract("Dzień dobry")).hasStatusOk().bodyJson().extractingPath("$.questions[*].topic").asArray()
                .containsExactly("TITLE", "TIME", "SERVINGS", "MEALS", "INGREDIENTS", "INSTRUCTIONS");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 4001})
    void rejectsEmptyAndTooLongText(int length) {
        assertThat(extract("a".repeat(length))).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void unavailableModelIsServiceUnavailable() {
        given(recipeReader.read(anyString())).willThrow(new NonTransientAiException("down"));

        assertThat(extract(TEXT)).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
    }

    private void modelReads(String title, List<String> times, String servings, List<Item> items, String instructions) {
        given(recipeReader.read(anyString()))
                .willReturn(new Reading(title, times, servings, List.of(MealType.BREAKFAST), items, instructions));
    }

    private MvcTestResult extract(String text) {
        return mvc.post().uri("/api/recipe-drafts").contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.createObjectNode().put("text", text).toString()).exchange();
    }
}
