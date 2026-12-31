package pl.mpospieszynski.mealplanner.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pl.mpospieszynski.mealplanner.account.AccountService;

@RestController
@RequestMapping("/api/recipes")
class RecipeController {

    private final RecipeService recipeService;
    private final NutritionService nutritionService;
    private final AccountService accountService;

    RecipeController(
            RecipeService recipeService, NutritionService nutritionService, AccountService accountService) {
        this.recipeService = recipeService;
        this.nutritionService = nutritionService;
        this.accountService = accountService;
    }

    /** Przepis widzi tylko osoba, która go dodała. */
    @PostMapping
    ResponseEntity<Recipe> add(@Valid @RequestBody NewRecipe newRecipe, @AuthenticationPrincipal OidcUser user) {
        Recipe recipe = recipeService.addOwn(accountService.getId(user), newRecipe);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .build(recipe.id());
        return ResponseEntity.created(location).body(recipe);
    }

    @GetMapping("/search")
    List<RecipeMatch> search(
            @RequestParam @NotBlank String query, @Valid RecipeFilter filter, @AuthenticationPrincipal OidcUser user) {
        return recipeService.search(accountService.getId(user), query, filter);
    }

    @GetMapping("/{id}")
    Recipe get(@PathVariable long id, @AuthenticationPrincipal OidcUser user) {
        return recipeService.findById(accountService.getId(user), id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recipe " + id + " not found"));
    }

    /** Szacunkowe wartości odżywcze jednej porcji. */
    @GetMapping("/{id}/nutrition")
    RecipeNutrition getNutrition(@PathVariable long id, @AuthenticationPrincipal OidcUser user) {
        return nutritionService.calculate(List.of(get(id, user))).get(id).rounded();
    }
}
