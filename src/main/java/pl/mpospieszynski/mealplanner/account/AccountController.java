package pl.mpospieszynski.mealplanner.account;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Jedyna część API dostępna przed zatwierdzeniem konta. */
@RestController
class AccountController {

    private final AccountService accountService;

    AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/api/account")
    ResponseEntity<OwnAccount> account(@AuthenticationPrincipal OidcUser user) {
        return ResponseEntity.of(accountService.find(user).map(account -> new OwnAccount(
                account.id(), account.name(), account.email(), account.status(), accountService.isAdmin(user))));
    }

    /** Działa też przed zatwierdzeniem i po odrzuceniu, bo usunąć swoje dane może każdy. */
    @DeleteMapping("/api/account")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal OidcUser user) {
        accountService.delete(user);
    }

    /** {@code admin} mówi stronie, czy pokazać ekran kont. Dostępu do niego pilnuje {@link SecurityConfiguration}. */
    record OwnAccount(long id, String name, String email, AccountStatus status, boolean admin) {
    }
}
