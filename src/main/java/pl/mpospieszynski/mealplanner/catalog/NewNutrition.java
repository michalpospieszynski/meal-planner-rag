package pl.mpospieszynski.mealplanner.catalog;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

/** Wartości odżywcze 100 g składnika. {@code sourceId} to numer FDC w USDA albo kod kreskowy. */
public record NewNutrition(
        @NotBlank String ingredient,
        @NotNull @PositiveOrZero @DecimalMax("900") @Digits(integer = 3, fraction = 2) BigDecimal energyKcal,
        @NotNull @PositiveOrZero @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal protein,
        @NotNull @PositiveOrZero @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal fat,
        @NotNull @PositiveOrZero @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal carbohydrates,
        @NotNull @PositiveOrZero @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal fibre,
        @Positive @Digits(integer = 2, fraction = 3) BigDecimal gramsPerMillilitre,
        @NotBlank String source,
        @NotBlank String sourceId) {
}
