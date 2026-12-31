package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;
import pl.mpospieszynski.mealplanner.catalog.IngredientRecognizer.Answer;
import pl.mpospieszynski.mealplanner.catalog.IngredientRecognizer.Verdict;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class IngredientRecognitionApiTests {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private IngredientRecognitionService recognitionService;

    @Autowired
    private IngredientService ingredientService;

    @MockitoBean
    private IngredientRecognizer recognizer;

    private long egg;
    private long eggs;

    @BeforeEach
    void setUp() {
        given(recognizer.model()).willReturn("model-testowy");
        egg = insert("jajko", "{EGGS}");
        eggs = insert("jajka", null);
    }

    @Test
    void certainAnswerMergesIngredientsAutomatically() {
        modelAnswers(Verdict.SAME, "jajko");

        assertThat(recognize(eggs)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {
                  "ingredient": {"name": "jajka", "allergens": null},
                  "verdict": "SAME",
                  "suggested": {"name": "jajko", "allergens": ["EGGS"], "aliases": ["jajka"]},
                  "model": "model-testowy",
                  "merged": true
                }
                """);
        assertPending("[]");
        assertThat(ingredientNames()).containsExactly("jajko");
        assertThat(aliasModel("jajka")).isEqualTo("model-testowy");
    }

    @Test
    void uncertainAnswerWaitsForHumanAndChangesNothing() {
        modelAnswers(Verdict.UNCERTAIN, "jajko");

        assertThat(recognize(eggs)).hasStatusOk().bodyJson().extractingPath("merged").isEqualTo(false);
        assertPending("[{\"ingredient\": {\"name\": \"jajka\"}, \"suggested\": {\"name\": \"jajko\"}}]");
        assertThat(ingredientNames()).containsExactly("jajka", "jajko");
    }

    @Test
    void modelIsAskedOncePerIngredientAndOnlyAboutOthers() {
        modelAnswers(Verdict.UNCERTAIN, null);

        recognize(eggs);
        assertThat(recognize(eggs)).hasStatusOk().bodyJson().extractingPath("verdict").isEqualTo("UNCERTAIN");

        verify(recognizer, times(1)).recognize("jajka", List.of("jajko"));
    }

    @Test
    void newIngredientDoesNotNeedApproval() {
        modelAnswers(Verdict.NEW, "jajko");

        assertThat(recognize(eggs)).hasStatusOk().bodyJson().extractingPath("suggested").isNull();
        assertPending("[]");
    }

    @Test
    void ingredientInventedByModelIsNotSuggested() {
        modelAnswers(Verdict.SAME, "jajo strusie");

        assertThat(recognize(eggs)).hasStatusOk().bodyJson().extractingPath("verdict").isEqualTo("UNCERTAIN");
        assertPending("[{\"ingredient\": {\"name\": \"jajka\"}, \"suggested\": null}]");
    }

    @Test
    void suggestionApprovedByHumanMergesIngredientsAndDisappears() {
        modelAnswers(Verdict.UNCERTAIN, "jajko");
        recognize(eggs);

        assertThat(mvc.put().uri("/api/ingredients/{id}/aliases/{alias}", egg, "jajka")).hasStatusOk();

        assertPending("[]");
        assertThat(ingredientNames()).containsExactly("jajko");
        assertThat(aliasModel("jajka")).isNull();
    }

    @Test
    void suggestionPointingToMergedIngredientDisappears() {
        long hen = insert("jajko kurze", null);
        given(recognizer.recognize(any(), any())).willReturn(new Answer(Verdict.UNCERTAIN, "jajka"));
        recognize(hen);

        assertThat(mvc.put().uri("/api/ingredients/{id}/aliases/{alias}", egg, "jajka")).hasStatusOk();

        assertPending("[]");
        assertThat(ingredientNames()).containsExactly("jajko", "jajko kurze");
    }

    @Test
    void differentAllergensPreventMergingAndLeaveDecisionToHuman() {
        long milk = insert("mleko", "{MILK}");
        modelAnswers(Verdict.SAME, "jajko");

        assertThat(recognize(milk)).hasStatusOk().bodyJson().extractingPath("merged").isEqualTo(false);

        assertPending("[{\"ingredient\": {\"name\": \"mleko\"}, \"suggested\": {\"name\": \"jajko\"}}]");
        assertThat(mvc.put().uri("/api/ingredients/{id}/aliases/{alias}", egg, "mleko")).hasStatus(HttpStatus.CONFLICT);
        assertThat(ingredientNames()).contains("mleko");
    }

    @Test
    void jobMergesOnlyEstimatedIngredient() {
        estimate(eggs, "{EGGS}", "{EGGS}");
        jdbcClient.sql("update ingredient set food_groups = '{EGGS}' where id = :id").param("id", egg).update();
        insert("przyprawa", null);
        modelAnswers(Verdict.SAME, "jajko");

        runJob();

        assertThat(ingredientNames()).containsExactly("jajko", "przyprawa");
        verify(recognizer, times(1)).recognize(any(), any());
    }

    /** Mleko kokosowe nie zniknie w mleku, nawet gdy agent się pomyli. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"{} | {EGGS}", "{EGGS} | {}"})
    void differentEstimatePreventsMergingAndIsNotAskedAgain(String allergens, String foodGroups) {
        estimate(eggs, allergens, foodGroups);
        jdbcClient.sql("update ingredient set food_groups = '{EGGS}' where id = :id").param("id", egg).update();
        modelAnswers(Verdict.SAME, "jajko");

        runJob();
        runJob();

        assertThat(ingredientNames()).containsExactly("jajka", "jajko");
        verify(recognizer, times(1)).recognize(any(), any());
    }

    @Test
    void failedQuestionIsRepeatedLater() {
        estimate(eggs, "{EGGS}", "{EGGS}");
        given(recognizer.recognize(any(), any())).willThrow(new NonTransientAiException("awaria"));

        runJob();
        runJob();

        verify(recognizer, times(1)).recognize(any(), any());
        assertThat(jdbcClient.sql("select estimate_after > now() from ingredient where id = :id").param("id", eggs)
                .query(Boolean.class).single()).isTrue();
    }

    private void runJob() {
        new IngredientRecognitionJob(recognitionService, ingredientService).recognizeNew();
    }

    private void estimate(long id, String allergens, String foodGroups) {
        jdbcClient.sql("""
                        update ingredient set allergens = cast(:allergens as text[]),
                            food_groups = cast(:foodGroups as text[]), estimated_by = 'model'
                        where id = :id
                        """)
                .param("allergens", allergens).param("foodGroups", foodGroups).param("id", id).update();
    }

    @Test
    void rejectedSuggestionStaysSeparateAndIsNotAskedAgain() {
        modelAnswers(Verdict.UNCERTAIN, "jajko");
        recognize(eggs);

        assertThat(markAsSeparate(eggs)).hasStatusOk();

        assertPending("[]");
        assertThat(recognize(eggs)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"verdict": "NEW", "suggested": null, "model": null}
                """);
        verify(recognizer, times(1)).recognize(any(), any());
    }

    @Test
    void humanDecisionPreventsAskingModel() {
        assertThat(markAsSeparate(eggs)).hasStatusOk();
        recognize(eggs);

        verify(recognizer, never()).recognize(any(), any());
    }

    @Test
    void modelFailureSavesNothing() {
        given(recognizer.recognize(any(), any())).willThrow(new NonTransientAiException("awaria"));

        assertThat(recognize(eggs)).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(jdbcClient.sql("select count(*) from ingredient_recognition").query(Long.class).single()).isZero();
    }

    @Test
    void unknownIngredientIsNotFound() {
        assertThat(recognize(-1)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(markAsSeparate(-1)).hasStatus(HttpStatus.NOT_FOUND);
    }

    private void modelAnswers(Verdict verdict, String ingredient) {
        given(recognizer.recognize(any(), any())).willReturn(new Answer(verdict, ingredient));
    }

    private MvcTestResult recognize(long id) {
        return mvc.post().uri("/api/ingredients/{id}/recognition", id).exchange();
    }

    private MvcTestResult markAsSeparate(long id) {
        return mvc.put().uri("/api/ingredients/{id}/recognition/separate", id).exchange();
    }

    private void assertPending(String expected) {
        assertThat(mvc.get().uri("/api/ingredients/recognitions")).hasStatusOk().bodyJson().isLenientlyEqualTo(expected);
    }

    private String aliasModel(String name) {
        return jdbcClient.sql("select model from ingredient_alias where name = :name")
                .param("name", name)
                .query((row, rowNumber) -> Optional.ofNullable(row.getString("model")))
                .single()
                .orElse(null);
    }

    private List<String> ingredientNames() {
        return jdbcClient.sql("select name from ingredient order by name").query(String.class).list();
    }

    private long insert(String name, String allergens) {
        return jdbcClient.sql("insert into ingredient (name, allergens) values (:name, cast(:allergens as text[])) returning id")
                .param("name", name)
                .param("allergens", allergens)
                .query(Long.class)
                .single();
    }
}
