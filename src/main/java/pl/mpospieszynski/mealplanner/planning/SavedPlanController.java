package pl.mpospieszynski.mealplanner.planning;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.mpospieszynski.mealplanner.account.AccountService;

/** Ulubione plany. Każdy widzi i zmienia tylko własne, a cudzy daje taką samą odpowiedź jak nieistniejący. */
@RestController
@RequestMapping("/api/saved-plans")
class SavedPlanController {

    private final SavedPlanService savedPlanService;
    private final AccountService accountService;

    SavedPlanController(SavedPlanService savedPlanService, AccountService accountService) {
        this.savedPlanService = savedPlanService;
        this.accountService = accountService;
    }

    @GetMapping
    List<SavedPlan.Summary> getAll(@AuthenticationPrincipal OidcUser user) {
        return savedPlanService.findAll(accountService.getId(user));
    }

    @GetMapping("/{id}")
    SavedPlan get(@PathVariable UUID id, @AuthenticationPrincipal OidcUser user) {
        return savedPlanService.get(accountService.getId(user), id);
    }

    /** Zapisuje plan w postaci z {@code POST /api/plans}. Ten sam {@code id} zastępuje plan, np. po wymianie dania. */
    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(@PathVariable UUID id, @RequestBody StorePlan plan, @AuthenticationPrincipal OidcUser user) {
        savedPlanService.save(accountService.getId(user), id, plan);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id, @AuthenticationPrincipal OidcUser user) {
        savedPlanService.delete(accountService.getId(user), id);
    }
}
