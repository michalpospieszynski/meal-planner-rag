package pl.mpospieszynski.mealplanner.planning;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import pl.mpospieszynski.mealplanner.catalog.Unit;

/** Ilość składnika w domu. Ta sama postać w prośbie i odpowiedzi, więc resztki można podać w następnej prośbie. */
public record StockItem(
        @NotBlank String ingredient,
        @NotNull @Positive @Digits(integer = 6, fraction = 3) BigDecimal amount,
        @NotNull Unit unit) {
}
