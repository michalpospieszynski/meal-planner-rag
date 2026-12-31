package pl.mpospieszynski.mealplanner.planning;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.math.BigDecimal;
import java.util.List;
import pl.mpospieszynski.mealplanner.catalog.AllergenWarning;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Product;
import pl.mpospieszynski.mealplanner.catalog.Recipe;

/**
 * {@code wastedPackages} to suma niezużytych części opakowań produktów nietrwałych, np. 0,75.
 * {@code cost} służy tylko do porównywania planów: to resztki, niedopasowanie do zapytania i kary za ostrzeżenia.
 */
public record MealPlan(
        List<Meal> meals, List<Purchase> purchases, double wastedPackages, @JsonIgnore double cost) {

    /** Dni są liczone od 1. {@code warnings} mówią, że przepis może zawierać wykluczony alergen. */
    public record Meal(int day, MealType type, Recipe recipe, List<AllergenWarning> warnings) {
    }

    /** {@code used} i {@code leftover} są w jednostce opakowania. */
    public record Purchase(Product product, int packages, BigDecimal used, BigDecimal leftover) {
    }
}
