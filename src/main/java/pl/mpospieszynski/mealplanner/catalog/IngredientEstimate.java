package pl.mpospieszynski.mealplanner.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.Set;

/** Dane składnika oszacowane przez model. {@code gramsPerPiece} to {@code null}, gdy nie liczy się go na sztuki. */
public record IngredientEstimate(
        @NotBlank String model,
        @NotNull Set<@NotNull Allergen> allergens,
        @NotNull Set<@NotNull FoodGroup> foodGroups,
        @Positive @DecimalMax("20000") @Digits(integer = 5, fraction = 2) BigDecimal gramsPerPiece,
        @NotNull @Valid NewNutrition nutrition) {
}
