package pl.mpospieszynski.mealplanner.catalog;

import java.util.List;
import java.util.Set;

/**
 * Gdy {@code allergens} to {@code null}, alergeny są nieznane. Pusty zbiór oznacza ich brak.
 * {@code possibleAllergens} to alergeny zależne od producenta, {@code null} oznacza, że nikt ich nie sprawdził.
 * Gdy {@code foodGroups} to {@code null}, grupy są nieznane.
 */
public record Ingredient(
        long id,
        String name,
        Set<Allergen> allergens,
        Set<Allergen> possibleAllergens,
        Set<FoodGroup> foodGroups,
        List<String> aliases) {
}
