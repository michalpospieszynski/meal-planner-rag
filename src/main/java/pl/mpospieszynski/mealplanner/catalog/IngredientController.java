package pl.mpospieszynski.mealplanner.catalog;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/ingredients")
class IngredientController {

    private final IngredientRepository ingredientRepository;

    IngredientController(IngredientRepository ingredientRepository) {
        this.ingredientRepository = ingredientRepository;
    }

    @GetMapping
    List<Ingredient> getAll() {
        return ingredientRepository.findAll();
    }

    @PutMapping("/{id}/allergens")
    Ingredient updateAllergens(@PathVariable long id, @RequestBody Set<@NotNull Allergen> allergens) {
        return ingredientRepository.updateAllergens(id, allergens)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Ingredient " + id + " not found"));
    }
}
