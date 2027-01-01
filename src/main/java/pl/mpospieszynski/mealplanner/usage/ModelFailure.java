package pl.mpospieszynski.mealplanner.usage;

import com.anthropic.errors.AnthropicServiceException;
import java.io.InterruptedIOException;
import java.util.stream.Stream;
import org.springframework.ai.chat.model.ChatResponse;

/** Dlaczego wywołanie modelu się nie udało. */
enum ModelFailure {
    TIMEOUT,
    /** Za dużo pytań naraz według dostawcy. */
    RATE_LIMIT,
    /** Dostawca nie przyjął pytania, np. przez zły klucz albo brak środków. */
    REJECTED,
    /** Dostawca ma awarię albo nie ma z nim połączenia. */
    UNAVAILABLE,
    /** Odpowiedź urwała się na limicie długości. */
    TRUNCATED,
    /** Model odmówił odpowiedzi. */
    REFUSED;

    static ModelFailure of(Throwable error) {
        if (Stream.iterate(error, cause -> cause != null, Throwable::getCause).limit(10)
                .anyMatch(InterruptedIOException.class::isInstance)) {
            return TIMEOUT;
        }
        if (error instanceof AnthropicServiceException exception && exception.statusCode() < 500) {
            return exception.statusCode() == 429 ? RATE_LIMIT : REJECTED;
        }
        return UNAVAILABLE;
    }

    /** {@code null}, gdy odpowiedź jest kompletna. */
    static ModelFailure of(ChatResponse response) {
        if (response == null || response.getResult() == null) {
            return REFUSED;
        }
        return switch (response.getResult().getMetadata().getFinishReasonCategory()) {
            case TRUNCATED -> TRUNCATED;
            case FILTERED -> REFUSED;
            default -> null;
        };
    }
}
