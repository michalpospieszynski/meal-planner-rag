package pl.mpospieszynski.mealplanner.extraction;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.stereotype.Component;

/**
 * Pobiera stronę wskazaną przez użytkownika. Serwer nie może przy tym sięgnąć do własnej sieci, dlatego sprawdzamy
 * adres przed każdym połączeniem, także po przekierowaniu. Tylko https: gdyby nazwa po sprawdzeniu wskazała inny
 * adres, usługa w sieci serwera nie ma certyfikatu dla tej nazwy, więc połączenie się nie uda.
 */
@Component
class PageFetcher {

    private static final int MAX_BYTES = 3_000_000;
    private static final int MAX_REDIRECTS = 5;
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    /** Na całość, razem z przekierowaniami i treścią. */
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    private final HttpClient httpClient;

    PageFetcher() {
        this(HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build());
    }

    PageFetcher(HttpClient httpClient) {
        this.httpClient = httpClient;
    }

    /** {@code charset} jest z nagłówka odpowiedzi albo {@code null}, wtedy podaje go sama strona. */
    record Page(byte[] html, String charset, URI address) {
    }

    /** @throws PageUnavailableException gdy strony nie wolno albo nie da się pobrać; powodu nie ujawnia użytkownikowi */
    Page fetch(String link) {
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        URI address = parse(link);
        for (int redirects = 0; redirects <= MAX_REDIRECTS; redirects++) {
            check(address);
            HttpResponse<byte[]> response = send(address, deadline);
            if (response.statusCode() / 100 == 3) {
                URI current = address;
                address = response.headers().firstValue("Location")
                        .map(location -> parse(resolve(current, location)))
                        .orElseThrow(() -> new PageUnavailableException("Redirect without location"));
                continue;
            }
            String type = response.headers().firstValue("Content-Type").orElse("").toLowerCase(Locale.ROOT);
            if (response.statusCode() != 200 || !(type.startsWith("text/html") || type.startsWith("application/xhtml+xml"))) {
                throw new PageUnavailableException("Status " + response.statusCode() + ", type " + type);
            }
            return new Page(response.body(), readCharset(type), address);
        }
        throw new PageUnavailableException("Too many redirects");
    }

    /** Link bez protokołu i http zamienia na https. */
    private static URI parse(String link) {
        String text = link.strip();
        String https = text.matches("(?i)https?://.*") ? text.replaceFirst("(?i)^https?://", "https://") : "https://" + text;
        try {
            URI uri = URI.create(https);
            // Bez części po #, bo serwer jej nie dostaje.
            return uri.getRawFragment() == null ? uri : URI.create(https.substring(0, https.indexOf('#')));
        } catch (IllegalArgumentException exception) {
            throw new PageUnavailableException("Invalid address", exception);
        }
    }

    private static String resolve(URI current, String location) {
        try {
            return current.resolve(location).toString();
        } catch (IllegalArgumentException exception) {
            throw new PageUnavailableException("Invalid redirect", exception);
        }
    }

    private static void check(URI address) {
        if (address.getHost() == null || address.getRawUserInfo() != null
                || address.getPort() != -1 && address.getPort() != 443) {
            throw new PageUnavailableException("Address not allowed");
        }
        try {
            if (!Arrays.stream(InetAddress.getAllByName(address.getHost())).allMatch(PublicAddress::isPublic)) {
                throw new PageUnavailableException("Address is not public");
            }
        } catch (IOException exception) {
            throw new PageUnavailableException("Unknown host", exception);
        }
    }

    /** Limit czasu żądania w HttpClient nie obejmuje pobierania treści, dlatego pilnujemy całości sami. */
    private HttpResponse<byte[]> send(URI address, long deadline) {
        HttpRequest request = HttpRequest.newBuilder(address)
                .header("User-Agent", "Mozilla/5.0 (compatible; RecipeReader/1.0)")
                .header("Accept", "text/html,application/xhtml+xml")
                .header("Accept-Language", "pl")
                .build();
        CompletableFuture<HttpResponse<byte[]>> response =
                httpClient.sendAsync(request, BodyHandlers.limiting(BodyHandlers.ofByteArray(), MAX_BYTES));
        try {
            return response.get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
        } catch (ExecutionException | TimeoutException exception) {
            throw new PageUnavailableException("Download failed", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new PageUnavailableException("Download interrupted", exception);
        } finally {
            response.cancel(true);
        }
    }

    private static String readCharset(String contentType) {
        int start = contentType.indexOf("charset=");
        return start < 0 ? null : contentType.substring(start + 8).split("[;\\s]")[0].replace("\"", "");
    }

    static class PageUnavailableException extends RuntimeException {

        PageUnavailableException(String message) {
            super(message);
        }

        PageUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
