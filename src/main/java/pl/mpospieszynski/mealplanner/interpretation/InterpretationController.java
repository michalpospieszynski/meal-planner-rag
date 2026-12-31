package pl.mpospieszynski.mealplanner.interpretation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.mpospieszynski.mealplanner.account.AccountService;
import pl.mpospieszynski.mealplanner.preferences.PreferencesService;

@RestController
@RequestMapping("/api/plan-requests")
class InterpretationController {

    private final RequestInterpreter requestInterpreter;
    private final PreferencesService preferencesService;
    private final AccountService accountService;

    InterpretationController(
            RequestInterpreter requestInterpreter,
            PreferencesService preferencesService,
            AccountService accountService) {
        this.requestInterpreter = requestInterpreter;
        this.preferencesService = preferencesService;
        this.accountService = accountService;
    }

    record NewRequest(@NotBlank @Size(max = 1000) String text) {
    }

    /** Tylko odczytuje prośbę i dodaje do niej zapisane preferencje. Plan powstaje osobno, gdy użytkownik zobaczy, jak została zrozumiana. */
    @PostMapping
    Interpretation interpret(@Valid @RequestBody NewRequest request, @AuthenticationPrincipal OidcUser user) {
        return requestInterpreter.interpret(request.text(), preferencesService.find(accountService.getId(user)));
    }
}
