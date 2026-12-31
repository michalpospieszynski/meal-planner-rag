package pl.mpospieszynski.mealplanner.planning;

import java.util.List;
import java.util.Map;
import java.util.Set;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Product;
import pl.mpospieszynski.mealplanner.catalog.RecipeIngredient;
import pl.mpospieszynski.mealplanner.catalog.RecipeMatch;
import pl.mpospieszynski.mealplanner.catalog.Store;

/**
 * {@code candidates} to przepisy dla każdego planowanego posiłku, od najlepiej pasującego, już po twardych filtrach.
 * {@code products} to po jednym produkcie na składnik. Te spoza {@code mainStore} są kupowane tylko z konieczności.
 * {@code catalogue} to produkty wszystkich sklepów. Składnik, którego nie dostarczy żaden z nich, użytkownik kupuje sam.
 * {@code pantry} to zapasy z domu, zużywane przed zakupami, z nazwami składników takimi jak w produktach.
 * {@code kept} to miejsca z ustalonym już przepisem. Przepisy na pozostałe wybiera algorytm.
 * {@code goal} to {@code null}, gdy wartości odżywcze nie mają wpływać na plan.
 * {@code ratings} to oceny użytkownika według id przepisu: {@code true} to plus, {@code false} to minus.
 * {@code ownRecipes} to id przepisów, które dodał użytkownik.
 */
record PlanRequest(
        int days,
        int people,
        Map<MealType, List<RecipeMatch>> candidates,
        Store mainStore,
        List<Product> products,
        List<Product> catalogue,
        List<StockItem> pantry,
        List<KeptMeal> kept,
        NutritionGoal goal,
        Map<Long, Boolean> ratings,
        Set<Long> ownRecipes) {

    /** Dni są liczone od 1. */
    record KeptMeal(int day, MealType type, long recipeId) {
    }

    PlanRequest(
            int days,
            int people,
            Map<MealType, List<RecipeMatch>> candidates,
            Store mainStore,
            List<Product> products,
            List<StockItem> pantry,
            List<KeptMeal> kept) {
        this(days, people, candidates, mainStore, products, products, pantry, kept, null, Map.of(), Set.of());
    }

    /** Czy ilość da się kupić w którymkolwiek sklepie, także innym niż wybrany. */
    boolean isInCatalogue(RecipeIngredient ingredient) {
        return catalogue.stream().anyMatch(product -> product.ingredient().equals(ingredient.name())
                && product.toPackageUnit(ingredient.amount(), ingredient.unit()) != null);
    }

    PlanRequest {
        if (days < 1 || people < 1 || candidates.isEmpty()) {
            throw new IllegalArgumentException("A plan needs at least one day, person and meal");
        }
    }
}
