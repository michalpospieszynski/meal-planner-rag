package pl.mpospieszynski.mealplanner.catalog;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Pytanie do modelu, bez którego wyszukiwanie może się obejść. */
final class ModelCall {

    private static final Logger LOG = LoggerFactory.getLogger(ModelCall.class);

    private ModelCall() {
    }

    /**
     * Zwraca odpowiedź albo nic, gdy model zawiódł lub nie zdążył. Klient Ollamy i rerankera nie ma domyślnie
     * limitu czasu, więc na zawieszony serwer użytkownik czekałby bez końca.
     */
    static <T> Optional<T> within(Duration limit, String model, Callable<T> call) {
        FutureTask<T> task = new FutureTask<>(call);
        Thread.ofVirtual().name(model).start(task);
        try {
            return Optional.of(task.get(limit.toMillis(), TimeUnit.MILLISECONDS));
        } catch (ExecutionException exception) {
            LOG.warn("The {} model failed, searching without it", model, exception.getCause());
        } catch (TimeoutException exception) {
            LOG.warn("The {} model did not answer in {} s, searching without it", model, limit.toSeconds());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } finally {
            task.cancel(true);
        }
        return Optional.empty();
    }
}
