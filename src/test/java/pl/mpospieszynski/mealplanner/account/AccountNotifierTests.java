package pl.mpospieszynski.mealplanner.account;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Resend jest podstawiony, więc żadna wiadomość nie wychodzi. */
class AccountNotifierTests {

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer resend = MockRestServiceServer.bindTo(builder).build();

    @Test
    void tellsAdministratorWhoIsWaiting() {
        resend.expect(requestTo("https://api.resend.com/emails"))
                .andExpect(header("Authorization", "Bearer klucz-testowy"))
                .andExpect(jsonPath("$.from").value("Planer <planer@example.com>"))
                .andExpect(jsonPath("$.to[0]").value("admin@example.com"))
                .andExpect(jsonPath("$.text").value(containsString("Ola")))
                .andExpect(jsonPath("$.text").value(containsString("ola@example.com (niepotwierdzony)")))
                .andExpect(jsonPath("$.text").value(containsString("https://planer.example")))
                .andRespond(withSuccess());

        notifier("klucz-testowy").accountIsWaiting("Ola", "ola@example.com", false);

        resend.verify();
    }

    @Test
    void sendsNothingWithoutKey() {
        notifier("").accountIsWaiting("Ola", "ola@example.com", true);

        resend.verify();
    }

    @Test
    void mailFailureDoesNotStopLogin() {
        resend.expect(requestTo("https://api.resend.com/emails")).andRespond(withServerError());

        assertThatCode(() -> notifier("klucz-testowy").accountIsWaiting(null, null, false)).doesNotThrowAnyException();

        resend.verify();
    }

    private AccountNotifier notifier(String apiKey) {
        return new AccountNotifier(
                builder, apiKey, "Planer <planer@example.com>", "https://planer.example", "admin@example.com");
    }
}
