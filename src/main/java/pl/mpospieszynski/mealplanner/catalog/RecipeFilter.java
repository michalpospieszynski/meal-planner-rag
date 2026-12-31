package pl.mpospieszynski.mealplanner.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.Set;

/** Twarde warunki wyszukiwania, sprawdzane w SQL. Pominięty warunek niczego nie ogranicza. */
public record RecipeFilter(
        Set<@NotNull Allergen> withoutAllergens,
        Set<@NotBlank String> withoutIngredients,
        @Positive Integer maxTimeMinutes,
        MealType mealType) {

    public static final RecipeFilter NONE = new RecipeFilter(null, null, null, null);

    public RecipeFilter {
        withoutAllergens = withoutAllergens == null ? Set.of() : withoutAllergens;
        withoutIngredients = withoutIngredients == null ? Set.of() : withoutIngredients;
    }
}
