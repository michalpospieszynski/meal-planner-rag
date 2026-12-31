package pl.mpospieszynski.mealplanner.account;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Pisze do administratora przez API Resend, że nowa osoba czeka na zatwierdzenie. Bez klucza nic nie wysyła. */
@Component
class AccountNotifier {

    private static final Logger LOG = LoggerFactory.getLogger(AccountNotifier.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final RestClient restClient;
    private final String apiKey;
    private final String from;
    private final String pageUrl;
    private final String adminEmail;

    @Autowired
    AccountNotifier(
            @Value("${mealplanner.notifications.resend-api-key}") String apiKey,
            @Value("${mealplanner.notifications.from}") String from,
            @Value("${mealplanner.notifications.page-url}") String pageUrl,
            @Value("${mealplanner.admin-email}") String adminEmail) {
        this(RestClient.builder().requestFactory(requestFactory()), apiKey, from, pageUrl, adminEmail);
    }

    AccountNotifier(RestClient.Builder builder, String apiKey, String from, String pageUrl, String adminEmail) {
        this.restClient = builder.baseUrl("https://api.resend.com").build();
        this.apiKey = apiKey.strip();
        this.from = from;
        this.pageUrl = pageUrl;
        this.adminEmail = adminEmail.strip();
    }

    /** Awaria poczty nie może zablokować logowania, bo konto i tak widać na liście „Konta”. */
    void accountIsWaiting(String name, String email, boolean emailVerified) {
        if (apiKey.isEmpty() || adminEmail.isEmpty()) {
            return;
        }
        // Zwykły tekst, a nie HTML: nazwę wpisuje obca osoba.
        String text = """
                Nowa osoba czeka na zatwierdzenie.

                Nazwa: %s
                E-mail: %s (%s)

                Zatwierdź lub odrzuć konto przyciskiem „Konta”: %s
                """.formatted(name == null ? "brak" : name, email == null ? "brak" : email,
                emailVerified ? "potwierdzony" : "niepotwierdzony", pageUrl);
        try {
            restClient.post()
                    .uri("/emails")
                    .headers(headers -> headers.setBearerAuth(apiKey))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "from", from,
                            "to", List.of(adminEmail),
                            "subject", "Meal Planner: nowe konto czeka na zatwierdzenie",
                            "text", text))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException exception) {
            LOG.error("Could not notify the administrator about a new account", exception);
        }
    }

    /** Nowa osoba czeka na koniec wysyłki, więc nie dłużej niż kilka sekund. */
    private static JdkClientHttpRequestFactory requestFactory() {
        JdkClientHttpRequestFactory factory =
                new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(TIMEOUT).build());
        factory.setReadTimeout(TIMEOUT);
        return factory;
    }
}
