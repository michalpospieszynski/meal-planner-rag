package pl.mpospieszynski.mealplanner.account;

import jakarta.servlet.DispatcherType;
import java.util.function.Predicate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

/**
 * Bez logowania dostępne są tylko strona startowa i polityka prywatności, a reszta wymaga konta zatwierdzonego przez administratora.
 * Gdy nie włączono żadnego sposobu logowania (profil {@code auth0} lub {@code local-login}), nikt nie wejdzie.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication
class SecurityConfiguration {

    /**
     * Przeglądarka uruchamia tylko skrypty z naszego adresu, więc przemycony w treści skrypt nie zadziała. {@code blob:} to podgląd
     * wybranego zdjęcia. Bez {@code form-action}, bo wylogowanie przekierowuje formularz do dostawcy logowania.
     */
    private static final String CONTENT_SECURITY_POLICY =
            "default-src 'self'; img-src 'self' blob:; object-src 'none'; base-uri 'none'; frame-ancestors 'none'";

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            AccountService accountService,
            ObjectProvider<ClientRegistrationRepository> clientRegistrations,
            ObjectProvider<LocalLoginFilter> localLogin) throws Exception {
        http.authorizeHttpRequests(requests -> requests
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers("/", "/index.html", "/privacy.html", "/app.css", "/app.js",
                        "/manifest.json", "/icons/*", "/actuator/health")
                .permitAll()
                .requestMatchers("/api/account").authenticated()
                // Słownik składników jest wspólny, a jego błąd może ukryć alergen przed wszystkimi.
                .requestMatchers(HttpMethod.GET, "/api/ingredients").access(onlyWhen(accountService::isApproved))
                .requestMatchers("/api/admin/**", "/api/ingredients/**").access(onlyWhen(accountService::isAdmin))
                .anyRequest().access(onlyWhen(accountService::isApproved)));
        http.headers(headers -> headers.contentSecurityPolicy(policy -> policy.policyDirectives(CONTENT_SECURITY_POLICY)));
        // Strona sama pokazuje przycisk logowania, więc API odpowiada kodem 401, a nie przekierowaniem.
        http.exceptionHandling(errors ->
                errors.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
        // Po zalogowaniu zawsze otwieramy stronę główną. Zapamiętany adres tworzyłby sesję przy każdym wejściu bez logowania.
        http.requestCache(cache -> cache.disable());
        http.csrf(csrf -> csrf
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                .csrfTokenRequestHandler(csrfTokenHandler()));

        ClientRegistrationRepository registrations = clientRegistrations.getIfAvailable();
        LocalLoginFilter localLoginFilter = localLogin.getIfAvailable();
        if (registrations != null && localLoginFilter != null) {
            throw new IllegalStateException("Profil local-login omija logowanie, więc nie można go łączyć z auth0");
        }
        if (registrations != null) {
            OidcUserService oidcUserService = new OidcUserService();
            http.oauth2Login(login -> login
                    .loginPage("/")
                    .defaultSuccessUrl("/", true)
                    .failureUrl("/?login=failed")
                    .userInfoEndpoint(endpoint -> endpoint.oidcUserService(request -> {
                        OidcUser user = oidcUserService.loadUser(request);
                        accountService.signIn(user);
                        return user;
                    })));
            // Kończy też sesję u dostawcy. Bez tego następne logowanie wpuściłoby tę samą osobę bez pytania.
            OidcClientInitiatedLogoutSuccessHandler logoutHandler =
                    new OidcClientInitiatedLogoutSuccessHandler(registrations);
            logoutHandler.setPostLogoutRedirectUri("{baseUrl}/");
            http.logout(logout -> logout.logoutSuccessHandler(logoutHandler));
        } else {
            http.logout(logout -> logout.logoutSuccessUrl("/"));
        }
        if (localLoginFilter != null) {
            http.addFilterBefore(localLoginFilter, AnonymousAuthenticationFilter.class);
        }
        return http.build();
    }

    private static AuthorizationManager<RequestAuthorizationContext> onlyWhen(Predicate<OidcUser> allowed) {
        return (authentication, request) -> new AuthorizationDecision(
                authentication.get().getPrincipal() instanceof OidcUser user && allowed.test(user));
    }

    /**
     * Token jest zwykłym tekstem w ciasteczku, które strona odczytuje i odsyła. Nie trafia do treści odpowiedzi,
     * więc nie trzeba go maskować. {@code null} sprawia, że ciasteczko powstaje już przy pierwszym wejściu.
     */
    private static CsrfTokenRequestAttributeHandler csrfTokenHandler() {
        CsrfTokenRequestAttributeHandler handler = new CsrfTokenRequestAttributeHandler();
        handler.setCsrfRequestAttributeName(null);
        return handler;
    }
}
