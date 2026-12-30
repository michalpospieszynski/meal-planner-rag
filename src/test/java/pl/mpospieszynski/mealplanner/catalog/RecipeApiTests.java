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
              "mealTypes": ["BREAKFAST", "DINNER"]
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
    void blankQueryIsRejected() {
        assertThat(mvc.get().uri("/api/recipes/search?query={query}", " "))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            title            | "Omlet"                   | " "
            instructions     | "Roztrzep jajka i usmaż." | null
            totalTimeMinutes | 10                        | 0
            servings         | 1                         | "dwie"
            mealTypes        | ["BREAKFAST", "DINNER"]   | []
            mealTypes        | ["BREAKFAST", "DINNER"]   | ["SNACK"]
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
                .containsOnlyKeys("title", "instructions", "totalTimeMinutes", "servings", "mealTypes");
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
