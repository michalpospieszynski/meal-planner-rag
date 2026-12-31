package pl.mpospieszynski.mealplanner.catalog;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record NewRecipeIngredient(
        @NotBlank String name,
        @NotNull @Positive @Digits(integer = 6, fraction = 3) BigDecimal amount,
        @NotNull Unit unit) {

    public NewRecipeIngredient {
        name = StorableText.clean(name);
    }
}
