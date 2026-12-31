package pl.mpospieszynski.mealplanner.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;

public record NewRecipe(
        @NotBlank String title,
        @NotBlank String instructions,
        @NotNull @Positive Integer totalTimeMinutes,
        @NotNull @Positive Integer servings,
        @NotEmpty Set<@NotNull MealType> mealTypes,
        @NotEmpty @Size(max = MAX_INGREDIENTS) List<@NotNull @Valid NewRecipeIngredient> ingredients) {

    /** Każdą nową nazwę sprawdza płatny model, więc bez tej granicy jeden przepis obszedłby dzienny limit. */
    static final int MAX_INGREDIENTS = 50;

    public NewRecipe {
        title = StorableText.clean(title);
        instructions = StorableText.clean(instructions);
    }
}
