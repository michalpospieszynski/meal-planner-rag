package pl.mpospieszynski.mealplanner.catalog;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Nazwa trafia do modelu, który szacuje alergeny, więc jest na tyle krótka, żeby trudno było ukryć w niej polecenie. */
public record NewRecipeIngredient(
        @NotBlank @Size(max = 100) String name,
        @NotNull @Positive @Digits(integer = 6, fraction = 3) BigDecimal amount,
        @NotNull Unit unit) {

    public NewRecipeIngredient {
        name = StorableText.clean(name);
    }
}
