package pl.mpospieszynski.mealplanner.rating;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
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

/** Każdy widzi i zmienia tylko własne oceny, bo adres nie zawiera id użytkownika. */
@RestController
@RequestMapping("/api/ratings")
class RatingController {

    private final RatingService ratingService;
    private final AccountService accountService;

    RatingController(RatingService ratingService, AccountService accountService) {
        this.ratingService = ratingService;
        this.accountService = accountService;
    }

    record NewRating(@NotNull Boolean liked) {
    }

    @GetMapping
    List<Rating> getAll(@AuthenticationPrincipal OidcUser user) {
        return ratingService.findAll(accountService.getId(user));
    }

    @PutMapping("/{recipeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void rate(
            @PathVariable long recipeId,
            @Valid @RequestBody NewRating rating,
            @AuthenticationPrincipal OidcUser user) {
        ratingService.rate(accountService.getId(user), recipeId, rating.liked());
    }

    @DeleteMapping("/{recipeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long recipeId, @AuthenticationPrincipal OidcUser user) {
        ratingService.delete(accountService.getId(user), recipeId);
    }
}
