package pl.mpospieszynski.mealplanner.planning;

import java.util.List;
import java.util.Map;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Product;
import pl.mpospieszynski.mealplanner.catalog.RecipeMatch;

/**
 * {@code candidates} to przepisy dla każdego planowanego posiłku, od najlepiej pasującego, już po twardych filtrach.
 * {@code products} pochodzą z jednego sklepu, po jednym na składnik.
 */
public record PlanRequest(int days, int people, Map<MealType, List<RecipeMatch>> candidates, List<Product> products) {

    public PlanRequest {
        if (days < 1 || people < 1 || candidates.isEmpty()) {
            throw new IllegalArgumentException("A plan needs at least one day, person and meal");
        }
    }
}
