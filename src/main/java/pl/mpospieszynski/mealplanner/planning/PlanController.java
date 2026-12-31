package pl.mpospieszynski.mealplanner.planning;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.mpospieszynski.mealplanner.account.AccountService;

@RestController
@RequestMapping("/api/plans")
class PlanController {

    private final PlanService planService;
    private final AccountService accountService;

    PlanController(PlanService planService, AccountService accountService) {
        this.planService = planService;
        this.accountService = accountService;
    }

    /** Tylko oblicza plan i niczego nie zapisuje. */
    @PostMapping
    StorePlan plan(@Valid @RequestBody NewPlan request, @AuthenticationPrincipal OidcUser user) {
        return planService.plan(accountService.getId(user), request);
    }

    /** Zwraca cały nowy plan: zmienia jeden posiłek i przelicza zakupy. Też niczego nie zapisuje. */
    @PostMapping("/swaps")
    StorePlan swap(@Valid @RequestBody MealSwap swap, @AuthenticationPrincipal OidcUser user) {
        return planService.swap(accountService.getId(user), swap);
    }

    /** Lista zakupów do wydruku. Pliku też nie zapisuje. */
    @PostMapping(value = "/shopping-list/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    byte[] shoppingListPdf(@Valid @RequestBody ShoppingDocument list) {
        return ShoppingPdf.write(list);
    }
}
