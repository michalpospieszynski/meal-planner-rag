package pl.mpospieszynski.mealplanner.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/recipes")
class RecipeController {

    private final RecipeService recipeService;
    private final NutritionService nutritionService;

    RecipeController(RecipeService recipeService, NutritionService nutritionService) {
        this.recipeService = recipeService;
        this.nutritionService = nutritionService;
    }

    @PostMapping
    ResponseEntity<Recipe> add(@Valid @RequestBody NewRecipe newRecipe) {
        Recipe recipe = recipeService.add(newRecipe);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .build(recipe.id());
        return ResponseEntity.created(location).body(recipe);
    }

    @GetMapping("/search")
    List<RecipeMatch> search(@RequestParam @NotBlank String query, @Valid RecipeFilter filter) {
        return recipeService.search(query, filter);
    }

    @GetMapping("/{id}")
    Recipe get(@PathVariable long id) {
        return recipeService.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recipe " + id + " not found"));
    }

    /** Szacunkowe wartości odżywcze jednej porcji. */
    @GetMapping("/{id}/nutrition")
    RecipeNutrition getNutrition(@PathVariable long id) {
        return nutritionService.calculate(List.of(get(id))).get(id).rounded();
    }
}
