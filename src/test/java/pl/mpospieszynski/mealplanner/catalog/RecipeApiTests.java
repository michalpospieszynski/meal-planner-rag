package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RecipeApiTests {

    private static final String OMELETTE = """
            {
              "title": "Omlet",
              "instructions": "Roztrzep jajka i usmaż.",
              "totalTimeMinutes": 10,
              "servings": 1,
              "mealTypes": ["BREAKFAST", "DINNER"],
              "ingredients": [
                {"name": "jajko", "amount": 3, "unit": "PIECE"},
                {"name": "masło", "amount": 7.5, "unit": "GRAM"}
              ]
            }
            """;

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @BeforeEach
    void stubEmbedding() {
        float[] embedding = new float[1024];
        embedding[0] = 1;
        when(embeddingModel.embed(anyString())).thenReturn(embedding);
    }

    @Test
    void savedRecipeCanBeReadFromReturnedLocation() {
        MvcTestResult created = post(OMELETTE);
        assertThat(created).hasStatus(HttpStatus.CREATED);

        String location = created.getResponse().getHeader("Location");
        assertThat(mvc.get().uri(location))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(OMELETTE);
    }

    /** Tekst z PDF-a miewa znak zerowy, którego PostgreSQL nie przyjmuje, albo połowę emoji. */
    @Test
    void charactersThatCannotBeStoredAreRemoved() {
        MvcTestResult created = post("""
                {"title": "Chał\\u0000ka", "instructions": "Zagnieć.\\nUpiecz \\ud83e\\uddc1 i podaj\\ud83e.", "totalTimeMinutes": 60,
                 "servings": 12, "mealTypes": ["SNACK"], "ingredients": [{"name": "ma\\u0000ngo", "amount": 30, "unit": "GRAM"}]}
                """);

        assertThat(created).hasStatus(HttpStatus.CREATED).bodyJson().isLenientlyEqualTo("""
                {"title": "Chałka", "instructions": "Zagnieć.\\nUpiecz 🧁 i podaj.", "ingredients": [{"name": "mango"}]}
                """);
    }

    @Test
    void savedRecipeCanBeFound() {
        post(OMELETTE);

        assertThat(mvc.get().uri("/api/recipes/search?query={query}", "coś z jajek"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[0].recipe.title")
                .isEqualTo("Omlet");
    }

    @Test
    void filterIsReadFromParameters() {
        post(OMELETTE);

        assertThat(mvc.get().uri("/api/recipes/search?query=omlet&maxTimeMinutes=10&mealType=DINNER"))
                .hasStatusOk().bodyJson().extractingPath("$.length()").isEqualTo(1);
        // Alergeny i grupy składników są nieznane, więc przepis odpada.
        assertThat(mvc.get().uri("/api/recipes/search?query=omlet&withoutAllergens=MILK,EGGS"))
                .hasStatusOk().bodyJson().extractingPath("$.length()").isEqualTo(0);
        assertThat(mvc.get().uri("/api/recipes/search?query=omlet&diet=VEGAN"))
                .hasStatusOk().bodyJson().extractingPath("$.length()").isEqualTo(0);
        assertThat(mvc.get().uri("/api/recipes/search?query=omlet&withoutIngredients=masło"))
                .hasStatusOk().bodyJson().extractingPath("$.length()").isEqualTo(0);
    }

    @ParameterizedTest
    @CsvSource({"withoutAllergens,MLEKO", "maxTimeMinutes,0", "maxTimeMinutes,kwadrans", "mealType,BRUNCH", "withoutGroups,MIESO", "diet,KETO"})
    void invalidFilterIsRejectedAndNamed(String parameter, String value) {
        assertThat(mvc.get().uri("/api/recipes/search?query=omlet&{parameter}={value}", parameter, value))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.errors").asMap().containsOnlyKeys(parameter);
    }

    @Test
    void unknownExcludedIngredientIsRejected() {
        assertThat(mvc.get().uri("/api/recipes/search?query=omlet&withoutIngredients=chlep"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void blankQueryIsRejected() {
        assertThat(mvc.get().uri("/api/recipes/search?query={query}", " "))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.errors").asMap().containsOnlyKeys("query");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            title            | "Omlet"                   | " "
            instructions     | "Roztrzep jajka i usmaż." | null
            totalTimeMinutes | 10                        | 0
            servings         | 1                         | "dwie"
            mealTypes        | ["BREAKFAST", "DINNER"]   | []
            mealTypes        | ["BREAKFAST", "DINNER"]   | ["BRUNCH"]
            """, quoteCharacter = '\'')
    void invalidFieldIsRejectedAndNamed(String field, String validValue, String invalidValue) {
        String key = "\"" + field + "\": ";
        String recipe = OMELETTE.replace(key + validValue, key + invalidValue);

        assertThat(post(recipe))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.errors")
                .asMap()
                .containsOnlyKeys(field);
    }

    @Test
    void allMissingFieldsAreNamedAtOnce() {
        assertThat(post("{}"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.errors")
                .asMap()
                .containsOnlyKeys("title", "instructions", "totalTimeMinutes", "servings", "mealTypes", "ingredients");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            name   | "jajko" | " "
            name   | "jajko" | "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
            amount | 3       | 0
            amount | 3       | 0.0001
            amount | 3       | 1000000
            unit   | "PIECE" | null
            """, quoteCharacter = '\'')
    void invalidIngredientIsRejectedAndNamed(String field, String validValue, String invalidValue) {
        String key = "\"" + field + "\": ";
        String recipe = OMELETTE.replace(key + validValue, key + invalidValue);

        assertThat(post(recipe))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.errors")
                .asMap()
                .containsOnlyKeys("ingredients[0]." + field);
    }

    @Test
    void unavailableModelIsReported() {
        when(embeddingModel.embed(anyString())).thenThrow(new ResourceAccessException("connection refused"));

        assertThat(post(OMELETTE))
                .hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void unknownRecipeIsNotFound() {
        assertThat(mvc.get().uri("/api/recipes/{id}", 0))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    private MvcTestResult post(String recipe) {
        return mvc.post().uri("/api/recipes")
                .contentType(MediaType.APPLICATION_JSON)
                .content(recipe)
                .exchange();
    }
}
