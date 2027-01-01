package pl.mpospieszynski.mealplanner.usage;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.observation.ChatModelObservationContext;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.language.ModelTask;

/** Zapisuje każde wywołanie modelu językowego. Spring AI samo zgłasza jego początek i koniec, także po błędzie. */
@Component
@EnableConfigurationProperties(ModelPrices.class)
class ModelCallRecorder implements ObservationHandler<ChatModelObservationContext> {

    private static final Logger LOG = LoggerFactory.getLogger(ModelCallRecorder.class);

    private record Start(long nanos) {
    }

    private final ModelCallRepository repository;
    private final ModelPrices prices;

    ModelCallRecorder(ModelCallRepository repository, ModelPrices prices) {
        this.repository = repository;
        this.prices = prices;
    }

    @Override
    public boolean supportsContext(Observation.Context context) {
        return context instanceof ChatModelObservationContext;
    }

    @Override
    public void onStart(ChatModelObservationContext context) {
        context.put(Start.class, new Start(System.nanoTime()));
    }

    /** Błąd zapisu trafia tylko do logów, bo użytkownik czeka na odpowiedź modelu, a nie na statystykę. */
    @Override
    public void onStop(ChatModelObservationContext context) {
        try {
            ModelTask task = ModelTask.of(context.getRequest());
            Start start = context.get(Start.class);
            if (task != null && start != null) {
                record(task, context, (System.nanoTime() - start.nanos()) / 1_000_000);
            }
        } catch (RuntimeException exception) {
            LOG.warn("Model call was not recorded", exception);
        }
    }

    private void record(ModelTask task, ChatModelObservationContext context, long millis) {
        ChatResponse response = context.getResponse();
        Usage usage = response == null ? null : response.getMetadata().getUsage();
        int input = usage == null || usage.getPromptTokens() == null ? 0 : usage.getPromptTokens();
        int output = usage == null || usage.getCompletionTokens() == null ? 0 : usage.getCompletionTokens();
        String model = context.getRequest().getOptions().getModel();
        ModelFailure failure = context.getError() != null ? ModelFailure.of(context.getError()) : ModelFailure.of(response);
        repository.save(task, model, millis, input, output, prices.cost(model, input, output), failure);
    }
}
