package pl.mpospieszynski.mealplanner.planning;

import java.util.List;
import java.util.Map;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Product;
import pl.mpospieszynski.mealplanner.catalog.RecipeMatch;
import pl.mpospieszynski.mealplanner.catalog.Store;

/**
 * {@code candidates} to przepisy dla każdego planowanego posiłku, od najlepiej pasującego, już po twardych filtrach.
 * {@code products} to po jednym produkcie na składnik. Te spoza {@code mainStore} są kupowane tylko z konieczności.
 * {@code pantry} to zapasy z domu, zużywane przed zakupami, z nazwami składników takimi jak w produktach.
 * {@code kept} to miejsca z ustalonym już przepisem. Przepisy na pozostałe wybiera algorytm.
 */
public record PlanRequest(
        int days,
        int people,
        Map<MealType, List<RecipeMatch>> candidates,
        Store mainStore,
        List<Product> products,
        List<StockItem> pantry,
        List<KeptMeal> kept) {

    /** Dni są liczone od 1. */
    public record KeptMeal(int day, MealType type, long recipeId) {
    }

    public PlanRequest {
        if (days < 1 || people < 1 || candidates.isEmpty()) {
            throw new IllegalArgumentException("A plan needs at least one day, person and meal");
        }
    }
}
