package pl.mpospieszynski.mealplanner.api;

import java.util.Map;
import java.util.TreeMap;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.core.JacksonException;

/** Zwraca błędy w formacie Problem Details (RFC 9457) i wskazuje w nich błędne pola. */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    /** Model AI nie odpowiada albo odrzucił żądanie, np. nie został pobrany. Szczegóły są w logach. */
    @ExceptionHandler({ResourceAccessException.class, TransientAiException.class, NonTransientAiException.class})
    ProblemDetail handleAiModelFailure(RuntimeException exception) {
        logger.error("AI model call failed", exception);
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "AI model is unavailable");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new TreeMap<>();
        exception.getFieldErrors().forEach(error -> errors.putIfAbsent(
                error.getField(), error.isBindingFailure() ? "invalid value" : error.getDefaultMessage()));
        ProblemDetail body = exception.getBody();
        body.setProperty("errors", errors);
        return handleExceptionInternal(exception, body, headers, status, request);
    }

    /** Błędy parametrów adresu, np. puste zapytanie albo ujemny czas w filtrze. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new TreeMap<>();
        exception.getParameterValidationResults().forEach(result -> result.getResolvableErrors().forEach(error ->
                errors.putIfAbsent(
                        error instanceof FieldError field
                                ? field.getField()
                                : result.getMethodParameter().getParameterName(),
                        error.getDefaultMessage())));
        ProblemDetail body = exception.getBody();
        body.setProperty("errors", errors);
        return handleExceptionInternal(exception, body, headers, status, request);
    }

    /** Wartość, której nie da się odczytać, np. nieznany posiłek albo tekst zamiast liczby. */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = createProblemDetail(exception, status, "Failed to read request", null, null, request);
        if (exception.getCause() instanceof JacksonException cause && !cause.getPath().isEmpty()) {
            JacksonException.Reference first = cause.getPath().getFirst();
            // Element listy nie ma nazwy, tylko numer.
            String field = first.getPropertyName() != null ? first.getPropertyName() : "[" + first.getIndex() + "]";
            body.setProperty("errors", Map.of(field, "invalid value"));
        }
        return handleExceptionInternal(exception, body, headers, status, request);
    }
}
