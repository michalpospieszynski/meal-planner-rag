package pl.mpospieszynski.mealplanner.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import java.util.Set;

public record NewRecipe(
        @NotBlank String title,
        @NotBlank String instructions,
        @NotNull @Positive Integer totalTimeMinutes,
        @NotNull @Positive Integer servings,
        @NotEmpty Set<@NotNull MealType> mealTypes,
        @NotEmpty List<@NotNull @Valid NewRecipeIngredient> ingredients) {

    public NewRecipe {
        title = StorableText.clean(title);
        instructions = StorableText.clean(instructions);
    }
}
