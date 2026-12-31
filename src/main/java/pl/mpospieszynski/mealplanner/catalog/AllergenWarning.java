package pl.mpospieszynski.mealplanner.catalog;

import java.util.Set;

/** Składnik, który zależnie od producenta może zawierać wykluczone alergeny. Trzeba sprawdzić etykietę. */
public record AllergenWarning(String ingredient, Set<Allergen> allergens) {
}
