package pl.mpospieszynski.mealplanner.account;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Loguje każde żądanie jako stałego użytkownika testowego, bez dostawcy tożsamości. Tylko do prób na własnym komputerze:
 * profil {@code local-login} ustawia też nasłuch wyłącznie na 127.0.0.1.
 */
class LocalLoginFilter extends OncePerRequestFilter {

    private final OidcUser user;

    private LocalLoginFilter(OidcUser user) {
        this.user = user;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new OAuth2AuthenticationToken(user, user.getAuthorities(), "local"));
        SecurityContextHolder.setContext(context);
        chain.doFilter(request, response);
    }

    @Configuration(proxyBeanMethods = false)
    @Profile("local-login")
    static class LocalLoginConfiguration {

        @Bean
        LocalLoginFilter localLoginFilter(AccountService accountService) {
            OidcIdToken token = OidcIdToken.withTokenValue("local")
                    .issuer("http://localhost/local-login")
                    .subject("local-user")
                    .claim("name", "Użytkownik testowy")
                    .claim("email", "test@localhost")
                    .claim("email_verified", true)
                    .expiresAt(Instant.MAX)
                    .build();
            OidcUser user = new DefaultOidcUser(AuthorityUtils.NO_AUTHORITIES, token);
            accountService.signIn(user);
            return new LocalLoginFilter(user);
        }

        /** Filtr działa tylko w łańcuchu Spring Security, a nie drugi raz jako zwykły filtr serwera. */
        @Bean
        FilterRegistrationBean<LocalLoginFilter> localLoginFilterRegistration(LocalLoginFilter filter) {
            FilterRegistrationBean<LocalLoginFilter> registration = new FilterRegistrationBean<>(filter);
            registration.setEnabled(false);
            return registration;
        }
    }
}
