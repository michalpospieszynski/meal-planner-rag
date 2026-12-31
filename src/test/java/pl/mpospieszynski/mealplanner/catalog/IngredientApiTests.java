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

    @Test
    void aliasIsAddedOnce() {
        long id = insert("jajko", "{EGGS}");

        putAlias(id, " Jajka ");
        assertThat(putAlias(id, "jajka"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"name": "jajko", "allergens": ["EGGS"], "aliases": ["jajka"]}
                        """);
    }

    @Test
    void ingredientNameIsNotItsOwnAlias() {
        assertThat(putAlias(insert("jajko", null), "jajko"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.aliases")
                .asArray()
                .isEmpty();
    }

    @Test
    void existingIngredientIsMergedWithItsRecipesAndAliases() {
        long egg = insert("jajko", "{EGGS}");
        long eggs = insert("jajka", null);
        putAlias(eggs, "jaja");
        jdbcClient.sql("""
                        with omelette as (
                            insert into recipe (title, instructions, total_time_minutes, servings, meal_types)
                            values ('Omlet', 'Usmaż.', 10, 1, '{BREAKFAST}')
                            returning id
                        )
                        insert into recipe_ingredient (recipe_id, position, ingredient_id, amount, unit)
                        select id, 0, :ingredientId, 3, 'PIECE' from omelette
                        """)
                .param("ingredientId", eggs)
                .update();

        assertThat(putAlias(egg, "jajka")).hasStatusOk();

        assertThat(mvc.get().uri("/api/ingredients"))
                .bodyJson()
                .isLenientlyEqualTo("""
                        [{"name": "jajko", "allergens": ["EGGS"], "aliases": ["jaja", "jajka"]}]
                        """);
        assertThat(jdbcClient.sql("select ingredient_id from recipe_ingredient").query(Long.class).single())
                .isEqualTo(egg);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{MILK}", "{}"})
    void ingredientWithDifferentAllergensIsNotMerged(String targetAllergens) {
        long butter = insert("masło", targetAllergens);
        insert("masło orzechowe", "{PEANUTS}");

        assertThat(putAlias(butter, "masło orzechowe")).hasStatus(HttpStatus.CONFLICT);
        assertThat(jdbcClient.sql("select count(*) from ingredient").query(Integer.class).single()).isEqualTo(2);
    }

    @Test
    void knownAllergensAreNotLostWhenTargetIsUnknown() {
        long target = insert("orzechy", null);
        insert("orzechy włoskie", "{NUTS}");

        assertThat(putAlias(target, "orzechy włoskie")).hasStatus(HttpStatus.CONFLICT);
    }

    /** Szacunek modelu nie blokuje połączenia i nie trafia do danych podanych przez człowieka. */
    @Test
    void estimateOfDuplicateIsDropped() {
        long target = insert("masło", "{MILK}");
        insert("masełko", "{MILK,SOYBEANS}");
        jdbcClient.sql("update ingredient set food_groups = '{DAIRY,MEAT}', estimated_by = 'model' where name = 'masełko'")
                .update();

        assertThat(putAlias(target, "masełko")).hasStatusOk().bodyJson()
                .isLenientlyEqualTo("{\"allergens\": [\"MILK\"], \"foodGroups\": null, \"estimatedBy\": null}");
    }

    @Test
    void editedEstimateBelongsToPerson() {
        long id = insert("tahini", "{SESAME}");
        jdbcClient.sql("update ingredient set estimated_by = 'model'").update();

        assertThat(mvc.put().uri("/api/ingredients/{id}/food-groups", id)
                        .contentType(MediaType.APPLICATION_JSON).content("[]"))
                .hasStatusOk().bodyJson().isLenientlyEqualTo("{\"allergens\": [\"SESAME\"], \"estimatedBy\": null}");
    }

    @Test
    void aliasOfAnotherIngredientIsNotTaken() {
        putAlias(insert("jajko", null), "jajka");

        assertThat(putAlias(insert("ser", null), "jajka"))
                .hasStatus(HttpStatus.CONFLICT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void aliasNeedsNameAndIngredient() {
        assertThat(putAlias(insert("jajko", null), " ")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(putAlias(0, "jajka")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void possibleAllergensAreReplaced() {
        long id = insert("chleb", "{GLUTEN}");

        assertThat(mvc.put().uri("/api/ingredients/{id}/possible-allergens", id)
                        .contentType(MediaType.APPLICATION_JSON).content("[\"MILK\"]"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("{\"allergens\": [\"GLUTEN\"], \"possibleAllergens\": [\"MILK\"]}");
    }

    @Test
    void foodGroupsAreReplaced() {
        long id = insert("feta", "{MILK}");

        assertThat(mvc.put().uri("/api/ingredients/{id}/food-groups", id)
                        .contentType(MediaType.APPLICATION_JSON).content("[\"DAIRY\", \"CHEESE\"]"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("{\"allergens\": [\"MILK\"], \"foodGroups\": [\"DAIRY\", \"CHEESE\"]}");
    }

    @Test
    void mergeKeepsPossibleAllergensOfBothIngredients() {
        long target = insert("chleb", "{GLUTEN}");
        insert("pieczywo", "{GLUTEN}");
        insert("chlebek", null);
        jdbcClient.sql("""
                update ingredient set possible_allergens = case name
                    when 'chleb' then '{MILK}'::text[] when 'pieczywo' then '{NUTS}'::text[] end
                """).update();

        assertThat(putAlias(target, "pieczywo")).hasStatusOk();
        assertThat(putAlias(target, "chlebek")).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("{\"possibleAllergens\": [\"MILK\", \"NUTS\"]}");
    }

    private MvcTestResult putAlias(long id, String alias) {
        return mvc.put().uri("/api/ingredients/{id}/aliases/{alias}", id, alias).exchange();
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
