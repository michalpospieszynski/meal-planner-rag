package pl.mpospieszynski.mealplanner.catalog;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.Set;

/**
 * Dane składnika sprawdzone przez człowieka. Brak {@code possibleAllergens} oznacza, że nie ma alergenów
 * zależnych od producenta, a brak {@code gramsPerPiece}, że waga sztuki jest nieznana lub niepotrzebna.
 */
public record IngredientDetails(
        @NotBlank String name,
        @NotNull Set<@NotNull Allergen> allergens,
        Set<@NotNull Allergen> possibleAllergens,
        @Positive @Digits(integer = 5, fraction = 2) BigDecimal gramsPerPiece) {

    public IngredientDetails {
        possibleAllergens = possibleAllergens == null ? Set.of() : possibleAllergens;
    }
}
