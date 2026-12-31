package pl.mpospieszynski.mealplanner.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Set;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Listę czyta każdy zatwierdzony użytkownik, a zmienia tylko administrator: pilnuje tego konfiguracja dostępu. */
@RestController
@RequestMapping("/api/ingredients")
class IngredientController {

    private final IngredientService ingredientService;

    IngredientController(IngredientService ingredientService) {
        this.ingredientService = ingredientService;
    }

    @GetMapping
    List<Ingredient> getAll() {
        return ingredientService.findAll();
    }

    @PutMapping("/{id}/allergens")
    Ingredient updateAllergens(@PathVariable long id, @RequestBody Set<@NotNull Allergen> allergens) {
        return ingredientService.updateAllergens(id, allergens);
    }

    @PutMapping("/{id}/possible-allergens")
    Ingredient updatePossibleAllergens(@PathVariable long id, @RequestBody Set<@NotNull Allergen> allergens) {
        return ingredientService.updatePossibleAllergens(id, allergens);
    }

    @PutMapping("/{id}/food-groups")
    Ingredient updateFoodGroups(@PathVariable long id, @RequestBody Set<@NotNull FoodGroup> foodGroups) {
        return ingredientService.updateFoodGroups(id, foodGroups);
    }

    @PutMapping("/{id}/aliases/{alias}")
    Ingredient addAlias(@PathVariable long id, @PathVariable @NotBlank String alias) {
        return ingredientService.addAlias(id, alias, null);
    }
}
