package pl.mpospieszynski.mealplanner.extraction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import pl.mpospieszynski.mealplanner.extraction.PageFetcher.Page;
import pl.mpospieszynski.mealplanner.extraction.PageFetcher.PageUnavailableException;

/** Adresy zapisane liczbami nie wymagają DNS, a klient jest podstawiony, więc testy nie łączą się z siecią. */
class PageFetcherTests {

    private final HttpClient httpClient = mock();
    private final PageFetcher fetcher = new PageFetcher(httpClient);

    @Test
    void fetchesPageOverHttps() {
        respond(response(200, "Content-Type", "text/html; charset=UTF-8"));

        Page page = fetcher.fetch(" http://8.8.8.8/zupa#komentarze ");

        assertThat(page).isEqualTo(new Page(page.html(), "utf-8", URI.create("https://8.8.8.8/zupa")));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "https://127.0.0.1/", "http://localhost:8080/actuator", "https://169.254.169.254/latest", "https://[::1]/",
        "https://8.8.8.8:5432/", "https://user@8.8.8.8/", "file:///etc/passwd", "ftp://8.8.8.8/", "https://", "nie link"})
    void neverConnectsToForbiddenAddress(String link) {
        assertUnavailable(link);
        then(httpClient).should(never()).sendAsync(any(), any());
    }

    /** Publiczna strona mogłaby odesłać do bazy albo panelu na serwerze. */
    @Test
    void checksAddressAfterRedirect() {
        respond(response(302, "Location", "https://10.0.0.5/"));

        assertUnavailable("https://8.8.8.8/");
        then(httpClient).should(times(1)).sendAsync(any(), any());
    }

    @Test
    void followsRedirectToPublicAddress() {
        respond(response(301, "Location", "/nowy"), response(200, "Content-Type", "text/html"));

        assertThat(fetcher.fetch("https://8.8.8.8/stary").address()).hasPath("/nowy");
    }

    @Test
    void stopsAfterTooManyRedirects() {
        respond(response(302, "Location", "/dalej"));

        assertUnavailable("https://8.8.8.8/");
        then(httpClient).should(times(6)).sendAsync(any(), any());
    }

    @Test
    void rejectsErrorsAndFilesOtherThanPages() {
        respond(response(404, "Content-Type", "text/html"), response(200, "Content-Type", "application/pdf"));

        assertUnavailable("https://8.8.8.8/");
        assertUnavailable("https://8.8.8.8/");
    }

    @Test
    void downloadFailureIsUnavailable() {
        given(httpClient.<byte[]>sendAsync(any(), any()))
                .willReturn(CompletableFuture.failedFuture(new IOException("too large")));

        assertUnavailable("https://8.8.8.8/");
    }

    private void assertUnavailable(String link) {
        assertThatExceptionOfType(PageUnavailableException.class).isThrownBy(() -> fetcher.fetch(link));
    }

    @SafeVarargs
    private void respond(HttpResponse<byte[]> first, HttpResponse<byte[]>... next) {
        var stub = given(httpClient.<byte[]>sendAsync(any(), any())).willReturn(CompletableFuture.completedFuture(first));
        for (HttpResponse<byte[]> response : next) {
            stub = stub.willReturn(CompletableFuture.completedFuture(response));
        }
    }

    private static HttpResponse<byte[]> response(int status, String header, String value) {
        HttpResponse<byte[]> response = mock();
        given(response.statusCode()).willReturn(status);
        given(response.headers()).willReturn(HttpHeaders.of(Map.of(header, List.of(value)), (name, text) -> true));
        given(response.body()).willReturn(new byte[] {1});
        return response;
    }
}
