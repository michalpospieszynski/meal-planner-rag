package pl.mpospieszynski.mealplanner.catalog;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;

/** {@code estimated} oznacza typową wielkość opakowania zamiast konkretnego produktu. Cena może być nieznana. */
public record NewProduct(
        @NotBlank String ingredient,
        @NotNull Store store,
        @NotBlank String name,
        @NotNull @Positive @Digits(integer = 6, fraction = 3) BigDecimal packageAmount,
        @NotNull Unit packageUnit,
        @NotNull Boolean durable,
        @NotNull Boolean estimated,
        @Positive @Digits(integer = 6, fraction = 2) BigDecimal price,
        LocalDate priceDate) {
}
