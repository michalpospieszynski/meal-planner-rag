package pl.mpospieszynski.mealplanner.preferences;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.mpospieszynski.mealplanner.account.AccountService;

/** Każdy czyta i zmienia tylko własne preferencje, bo adres nie zawiera id użytkownika. */
@RestController
@RequestMapping("/api/preferences")
class PreferencesController {

    private final PreferencesService preferencesService;
    private final AccountService accountService;

    PreferencesController(PreferencesService preferencesService, AccountService accountService) {
        this.preferencesService = preferencesService;
        this.accountService = accountService;
    }

    @GetMapping
    Preferences get(@AuthenticationPrincipal OidcUser user) {
        return preferencesService.find(accountService.getId(user));
    }

    @PutMapping
    Preferences replace(@Valid @RequestBody Preferences preferences, @AuthenticationPrincipal OidcUser user) {
        return preferencesService.save(accountService.getId(user), preferences);
    }
}
