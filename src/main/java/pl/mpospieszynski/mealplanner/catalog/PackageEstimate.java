package pl.mpospieszynski.mealplanner.catalog;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;

/**
 * Typowe opakowanie oszacowane przez model. Gdy zwykły supermarket tego nie sprzedaje, wielkość, jednostka i trwałość
 * to {@code null}.
 */
public record PackageEstimate(
        @NotBlank String model,
        @DecimalMin("1") @DecimalMax("5000") @Digits(integer = 4, fraction = 3) BigDecimal amount,
        Unit unit,
        Boolean durable) {

    public static PackageEstimate notSold(String model) {
        return new PackageEstimate(model, null, null, null);
    }
}
