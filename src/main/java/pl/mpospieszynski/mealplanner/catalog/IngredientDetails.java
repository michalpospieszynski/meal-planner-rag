package pl.mpospieszynski.mealplanner.catalog;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.Set;

/**
 * Dane składnika sprawdzone przez człowieka. Brak {@code foodGroups} oznacza grupy nieznane,
 * brak {@code possibleAllergens}, że nie ma alergenów
 * zależnych od producenta, a brak {@code gramsPerPiece}, że waga sztuki jest nieznana lub niepotrzebna.
 * Składnik {@code staple} może powtarzać się w planie, a brak wartości nie zmienia zapisanej.
 */
public record IngredientDetails(
        @NotBlank String name,
        @NotNull Set<@NotNull Allergen> allergens,
        Set<@NotNull Allergen> possibleAllergens,
        Set<@NotNull FoodGroup> foodGroups,
        @Positive @Digits(integer = 5, fraction = 2) BigDecimal gramsPerPiece,
        Boolean staple) {

    public IngredientDetails {
        possibleAllergens = possibleAllergens == null ? Set.of() : possibleAllergens;
    }
}
