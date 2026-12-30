package pl.mpospieszynski.mealplanner.catalog;

import java.util.Set;

/** Gdy {@code allergens} to {@code null}, alergeny są nieznane. Pusty zbiór oznacza ich brak. */
public record Ingredient(long id, String name, Set<Allergen> allergens) {
}
