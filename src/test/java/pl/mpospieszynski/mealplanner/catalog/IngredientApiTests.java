package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class IngredientApiTests {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void ingredientsWithUnknownAllergensAreListedFirst() {
        insert("masło", "{MILK}");
        insert("woda", null);
        insert("cukier", "{}");

        assertThat(mvc.get().uri("/api/ingredients"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        [
                          {"name": "woda", "allergens": null},
                          {"name": "cukier", "allergens": []},
                          {"name": "masło", "allergens": ["MILK"]}
                        ]
                        """);
    }

    @ParameterizedTest
    @ValueSource(strings = {"[\"GLUTEN\", \"MILK\"]", "[]"})
    void allergensAreReplaced(String allergens) {
        long id = insert("masło", "{EGGS}");

        assertThat(putAllergens(id, allergens)).hasStatusOk();
        assertThat(mvc.get().uri("/api/ingredients"))
                .bodyJson()
                .isLenientlyEqualTo("[{\"name\": \"masło\", \"allergens\": " + allergens + "}]");
    }

    @ParameterizedTest
    @ValueSource(strings = {"[\"MILK\", \"KURZ\"]", "[null]", "null", "", "\"MILK\"", "{}"})
    void invalidAllergensAreRejected(String allergens) {
        long id = insert("masło", "{EGGS}");

        assertThat(putAllergens(id, allergens))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(jdbcClient.sql("select allergens::text from ingredient").query(String.class).single())
                .isEqualTo("{EGGS}");
    }

    @Test
    void invalidAllergenIsIndicatedByPosition() {
        assertThat(putAllergens(insert("masło", null), "[\"MILK\", \"KURZ\"]"))
                .bodyJson()
                .extractingPath("$.errors")
                .asMap()
                .containsOnlyKeys("[1]");
    }

    @Test
    void unknownIngredientIsNotFound() {
        assertThat(putAllergens(0, "[]"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    private long insert(String name, String allergens) {
        return jdbcClient.sql("""
                        insert into ingredient (name, allergens)
                        values (:name, cast(:allergens as text[]))
                        returning id
                        """)
                .param("name", name)
                .param("allergens", allergens)
                .query(Long.class)
                .single();
    }

    private MvcTestResult putAllergens(long id, String allergens) {
        return mvc.put().uri("/api/ingredients/{id}/allergens", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(allergens)
                .exchange();
    }
}
