package pl.mpospieszynski.mealplanner.usage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.observation.ChatModelObservationContext;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.context.WebApplicationContext;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;
import pl.mpospieszynski.mealplanner.account.AccountService;
import pl.mpospieszynski.mealplanner.language.ModelTask;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ModelUsageTests {

    private static final String HAIKU = "claude-haiku-5-5";

    private final OidcUser admin =
            TestcontainersConfiguration.user("admin-1", TestcontainersConfiguration.ADMIN_EMAIL, true);

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AccountService accountService;

    @Autowired
    private ObservationRegistry observationRegistry;

    @Autowired
    private JdbcClient jdbcClient;

    private MockMvcTester mvc;

    @BeforeEach
    void setUp() {
        deleteCalls();
        accountService.signIn(admin);
        mvc = MockMvcTester.from(context, builder -> builder.apply(springSecurity()).build());
    }

    @AfterEach
    void deleteCalls() {
        jdbcClient.sql("delete from model_call").update();
        jdbcClient.sql("delete from app_user").update();
    }

    @Test
    void recordsCostOfEveryTask() {
        call(ModelTask.RECIPE, HAIKU, "end_turn");
        call(ModelTask.RECIPE, HAIKU, "end_turn");
        call(ModelTask.INGREDIENT_MERGE, "claude-opus-5-6", "end_turn");

        // 2 razy po 1000 tokenów wejściowych i 500 wyjściowych: 2 * (0,0001 + 0,00025).
        assertThat(usage(1)).bodyJson().isLenientlyEqualTo("""
                {"tasks": [{"task": "INGREDIENT_MERGE", "calls": 1, "failures": 0, "costUsd": 0.014, "unpriced": 0},
                           {"task": "RECIPE", "model": "claude-haiku-5-5", "calls": 2, "failures": 0, "costUsd": 0.0007}],
                 "failures": []}
                """);
    }

    @Test
    void unknownPriceIsReported() {
        call(ModelTask.RECIPE, "nowy-model", "end_turn");

        assertThat(usage(1)).bodyJson().extractingPath("$.tasks[0].unpriced").isEqualTo(1);
    }

    @ParameterizedTest
    @CsvSource({"max_tokens, TRUNCATED", "refusal, REFUSED"})
    void incompleteAnswerIsFailureThatCosts(String finishReason, String failure) {
        call(ModelTask.PLAN_DESCRIPTION, HAIKU, finishReason);

        assertThat(usage(1)).bodyJson().extractingPath("$.failures[0].failure").isEqualTo(failure);
        assertThat(usage(1)).bodyJson().extractingPath("$.tasks[0].costUsd").isEqualTo(0.00035);
    }

    @Test
    void errorIsRecordedWithoutTypicalTime() {
        ChatModelObservationContext call = context(ModelTask.IMAGE, HAIKU);
        Observation observation = observe(call);
        observation.error(new IllegalStateException(new SocketTimeoutException()));
        observation.stop();

        assertThat(usage(1)).bodyJson().isLenientlyEqualTo("""
                {"tasks": [{"task": "IMAGE", "calls": 1, "failures": 1, "typicalMillis": null}],
                 "failures": [{"task": "IMAGE", "failure": "TIMEOUT", "calls": 1}]}
                """);
    }

    @Test
    void otherQuestionsAreNotRecorded() {
        observe(context(new UserMessage("x"), HAIKU)).stop();

        assertThat(count()).isZero();
    }

    /** Dzień zaczyna się o północy w Polsce, a po 90 dniach wiersz znika przy następnym zapisie. */
    @Test
    void countsDaysAndForgetsOldCalls() {
        insert("((now() at time zone 'Europe/Warsaw')::date::timestamp at time zone 'Europe/Warsaw')");
        insert("((now() at time zone 'Europe/Warsaw')::date::timestamp at time zone 'Europe/Warsaw') - interval '1 second'");
        insert("now() - interval '91 days'");

        assertThat(usage(1)).bodyJson().extractingPath("$.tasks[0].calls").isEqualTo(1);
        assertThat(usage(7)).bodyJson().extractingPath("$.tasks[0].calls").isEqualTo(2);
        call(ModelTask.RECIPE, HAIKU, "end_turn");
        assertThat(count()).isEqualTo(3);
    }

    @Test
    void failedWriteDoesNotBreakAnswer() {
        ModelCallRepository broken = mock();
        willThrow(new IllegalStateException("baza")).given(broken)
                .save(any(), any(), anyLong(), anyInt(), anyInt(), any(), any());
        ModelCallRecorder recorder = new ModelCallRecorder(broken, new ModelPrices(Map.of()));
        ChatModelObservationContext call = context(ModelTask.RECIPE, HAIKU);
        recorder.onStart(call);

        assertThatCode(() -> recorder.onStop(call)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 91})
    void rejectsWrongPeriod(int days) {
        assertThat(usage(days)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void onlyAdminSeesUsage() {
        OidcUser ola = TestcontainersConfiguration.user("ola", "ola@example.com", true);

        assertThat(mvc.get().uri("/api/admin/model-usage?days=1").with(oidcLogin().oidcUser(ola)))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/admin/model-usage?days=1")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MvcTestResult usage(int days) {
        return mvc.get().uri("/api/admin/model-usage?days=" + days).with(oidcLogin().oidcUser(admin)).exchange();
    }

    private void call(ModelTask task, String model, String finishReason) {
        ChatModelObservationContext call = context(task, model);
        Observation observation = observe(call);
        call.setResponse(new ChatResponse(
                List.of(new Generation(new AssistantMessage("{}"),
                        ChatGenerationMetadata.builder().finishReason(finishReason).build())),
                ChatResponseMetadata.builder().usage(new DefaultUsage(1000, 500)).build()));
        observation.stop();
    }

    private Observation observe(ChatModelObservationContext call) {
        return Observation.start("model", () -> call, observationRegistry);
    }

    private static ChatModelObservationContext context(ModelTask task, String model) {
        return context(task.message("x"), model);
    }

    private static ChatModelObservationContext context(UserMessage message, String model) {
        return ChatModelObservationContext.builder()
                .prompt(new Prompt(message, ChatOptions.builder().model(model).build()))
                .provider("anthropic")
                .build();
    }

    private void insert(String calledAt) {
        jdbcClient.sql("""
                insert into model_call (called_at, task, model, duration_ms, input_tokens, output_tokens, cost_usd)
                values (%s, 'RECIPE', 'claude-haiku-5-5', 1000, 1, 1, 0)
                """.formatted(calledAt)).update();
    }

    private int count() {
        return jdbcClient.sql("select count(*) from model_call").query(Integer.class).single();
    }
}
