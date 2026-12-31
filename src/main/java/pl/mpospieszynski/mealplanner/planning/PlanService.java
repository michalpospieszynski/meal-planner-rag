package pl.mpospieszynski.mealplanner.planning;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pl.mpospieszynski.mealplanner.catalog.IngredientService;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Product;
import pl.mpospieszynski.mealplanner.catalog.ProductService;
import pl.mpospieszynski.mealplanner.catalog.RecipeMatch;
import pl.mpospieszynski.mealplanner.catalog.RecipeService;
import pl.mpospieszynski.mealplanner.catalog.Store;

@Service
class PlanService {

    /** Tyle najlepiej pasujących przepisów na posiłek dostaje algorytm. Więcej to mniej resztek, ale gorsze dopasowanie. */
    private static final int CANDIDATES_PER_MEAL = 20;

    private final RecipeService recipeService;
    private final IngredientService ingredientService;
    private final ProductService productService;
    private final MealPlanner mealPlanner;

    PlanService(
            RecipeService recipeService,
            IngredientService ingredientService,
            ProductService productService,
            MealPlanner mealPlanner) {
        this.recipeService = recipeService;
        this.ingredientService = ingredientService;
        this.productService = productService;
        this.mealPlanner = mealPlanner;
    }

    /**
     * Najpierw układa plan osobno dla każdego sklepu i wybiera tańszy, czyli ten z mniejszą liczbą ostrzeżeń, a potem
     * z mniejszymi resztkami i lepszym dopasowaniem. Dopiero gdy żaden sklep nie wystarcza, dzieli zakupy na dwa.
     */
    StorePlan plan(NewPlan request) {
        Map<MealType, List<RecipeMatch>> candidates = new EnumMap<>(MealType.class);
        for (MealType meal : request.meals()) {
            candidates.put(meal, recipeService.search(request.query(), request.filterFor(meal), CANDIDATES_PER_MEAL));
        }
        List<StockItem> pantry = request.pantry().stream()
                .map(item -> new StockItem(
                        ingredientService.getByNameOrAlias(item.ingredient()).name(), item.amount(), item.unit()))
                .toList();
        Map<Store, List<Product>> products = new EnumMap<>(Store.class);
        for (Store store : Store.values()) {
            products.put(store, productService.findByStore(store));
        }

        List<StorePlan> plans = new ArrayList<>();
        products.forEach((store, available) ->
                mealPlanner.plan(new PlanRequest(request.days(), request.people(), candidates, store, available, pantry))
                        .ifPresent(plan -> plans.add(new StorePlan(store, null, plan))));
        if (plans.isEmpty()) {
            products.forEach((main, mainProducts) -> products.forEach((second, secondProducts) -> {
                if (main != second) {
                    List<Product> available = withMissing(mainProducts, secondProducts);
                    mealPlanner.plan(new PlanRequest(request.days(), request.people(), candidates, main, available, pantry))
                            .ifPresent(plan -> plans.add(new StorePlan(main, second, plan)));
                }
            }));
        }
        return plans.stream()
                .min(Comparator.comparingDouble(result -> result.plan().cost()))
                .orElseThrow(() -> noPlan(candidates));
    }

    /** Produkty głównego sklepu i te z drugiego, których w głównym nie ma. */
    private static List<Product> withMissing(List<Product> mainProducts, List<Product> secondProducts) {
        Set<String> inMain = mainProducts.stream().map(Product::ingredient).collect(Collectors.toSet());
        return Stream.concat(
                        mainProducts.stream(),
                        secondProducts.stream().filter(product -> !inMain.contains(product.ingredient())))
                .toList();
    }

    private static ResponseStatusException noPlan(Map<MealType, List<RecipeMatch>> candidates) {
        String found = candidates.entrySet().stream()
                .map(meal -> meal.getKey() + " " + meal.getValue().size())
                .collect(Collectors.joining(", "));
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                "No plan follows the rules, even with two stores. Recipes found: " + found);
    }
}
