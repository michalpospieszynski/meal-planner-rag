package pl.mpospieszynski.mealplanner.description;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.mpospieszynski.mealplanner.account.AccountService;
import pl.mpospieszynski.mealplanner.usage.UsageKind;
import pl.mpospieszynski.mealplanner.usage.UsageLimiter;

@RestController
@RequestMapping("/api/plan-descriptions")
class DescriptionController {

    private final DescriptionService descriptionService;
    private final AccountService accountService;
    private final UsageLimiter usageLimiter;

    DescriptionController(
            DescriptionService descriptionService, AccountService accountService, UsageLimiter usageLimiter) {
        this.descriptionService = descriptionService;
        this.accountService = accountService;
        this.usageLimiter = usageLimiter;
    }

    /** Osobno od planu, żeby plan nie czekał na model i działał także bez niego. */
    @PostMapping
    PlanDescription describe(@Valid @RequestBody NewDescription request, @AuthenticationPrincipal OidcUser user) {
        long userId = accountService.getId(user);
        usageLimiter.use(userId, UsageKind.AI_REQUEST);
        return descriptionService.describe(userId, request);
    }
}
