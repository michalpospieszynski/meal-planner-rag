package pl.mpospieszynski.mealplanner.account;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Jedyna część API dostępna przed zatwierdzeniem konta. */
@RestController
class AccountController {

    private final AccountService accountService;

    AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/api/account")
    ResponseEntity<Account> account(@AuthenticationPrincipal OidcUser user) {
        return ResponseEntity.of(accountService.find(user));
    }
}
