package pl.mpospieszynski.mealplanner.catalog;

import java.math.BigDecimal;
import java.util.Set;

/** Gdy {@code allergens} to {@code null}, alergeny są nieznane. Pusty zbiór oznacza ich brak. */
public record RecipeIngredient(String name, BigDecimal amount, Unit unit, Set<Allergen> allergens) {
}
