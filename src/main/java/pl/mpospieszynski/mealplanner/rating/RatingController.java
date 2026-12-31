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
import org.springframework.web.server.ResponseStatusException;
import pl.mpospieszynski.mealplanner.account.AccountService;
import pl.mpospieszynski.mealplanner.catalog.RecipeService;

/** Każdy widzi i zmienia tylko własne oceny, bo adres nie zawiera id użytkownika. */
@RestController
@RequestMapping("/api/ratings")
class RatingController {

    private final RatingRepository ratingRepository;
    private final RecipeService recipeService;
    private final AccountService accountService;

    RatingController(
            RatingRepository ratingRepository, RecipeService recipeService, AccountService accountService) {
        this.ratingRepository = ratingRepository;
        this.recipeService = recipeService;
        this.accountService = accountService;
    }

    record NewRating(@NotNull Boolean liked) {
    }

    @GetMapping
    List<Rating> getAll(@AuthenticationPrincipal OidcUser user) {
        return ratingRepository.findAll(accountService.getId(user));
    }

    /** Cudzy przepis daje taką samą odpowiedź jak nieistniejący, żeby nie zdradzić, że jest w bazie. */
    @PutMapping("/{recipeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void rate(
            @PathVariable long recipeId,
            @Valid @RequestBody NewRating rating,
            @AuthenticationPrincipal OidcUser user) {
        long userId = accountService.getId(user);
        if (recipeService.findById(userId, recipeId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Recipe " + recipeId + " not found");
        }
        ratingRepository.save(userId, recipeId, rating.liked());
    }

    @DeleteMapping("/{recipeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long recipeId, @AuthenticationPrincipal OidcUser user) {
        ratingRepository.delete(accountService.getId(user), recipeId);
    }
}
