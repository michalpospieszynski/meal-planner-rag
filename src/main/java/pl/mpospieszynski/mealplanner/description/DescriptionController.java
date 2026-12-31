package pl.mpospieszynski.mealplanner.description;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.mpospieszynski.mealplanner.account.AccountService;

@RestController
@RequestMapping("/api/plan-descriptions")
class DescriptionController {

    private final DescriptionService descriptionService;
    private final AccountService accountService;

    DescriptionController(DescriptionService descriptionService, AccountService accountService) {
        this.descriptionService = descriptionService;
        this.accountService = accountService;
    }

    /** Osobno od planu, żeby plan nie czekał na model i działał także bez niego. */
    @PostMapping
    PlanDescription describe(@Valid @RequestBody NewDescription request, @AuthenticationPrincipal OidcUser user) {
        return descriptionService.describe(accountService.getId(user), request);
    }
}
