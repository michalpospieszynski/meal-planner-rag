package pl.mpospieszynski.mealplanner.planning;

import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.ProductService;
import pl.mpospieszynski.mealplanner.catalog.RecipeMatch;
import pl.mpospieszynski.mealplanner.catalog.RecipeService;
import pl.mpospieszynski.mealplanner.catalog.Store;

@Service
class PlanService {

    /** Tyle najlepiej pasujących przepisów na posiłek dostaje algorytm. Więcej to mniej resztek, ale gorsze dopasowanie. */
    private static final int CANDIDATES_PER_MEAL = 20;

    private final RecipeService recipeService;
    private final ProductService productService;
    private final MealPlanner mealPlanner;

    PlanService(RecipeService recipeService, ProductService productService, MealPlanner mealPlanner) {
        this.recipeService = recipeService;
        this.productService = productService;
        this.mealPlanner = mealPlanner;
    }

    /** Układa plan osobno dla każdego sklepu i wybiera ten z mniejszą liczbą ostrzeżeń, a potem z mniejszymi resztkami. */
    StorePlan plan(NewPlan request) {
        Map<MealType, List<RecipeMatch>> candidates = new EnumMap<>(MealType.class);
        for (MealType meal : request.meals()) {
            candidates.put(meal, recipeService.search(request.query(), request.filterFor(meal), CANDIDATES_PER_MEAL));
        }
        return Arrays.stream(Store.values())
                .flatMap(store -> mealPlanner.plan(new PlanRequest(
                                request.days(), request.people(), candidates, productService.findByStore(store)))
                        .map(plan -> new StorePlan(store, plan)).stream())
                .min(Comparator.comparingLong((StorePlan result) -> result.plan().mealsWithWarnings())
                        .thenComparingDouble(result -> result.plan().wastedPackages()))
                .orElseThrow(() -> noPlan(candidates));
    }

    private static ResponseStatusException noPlan(Map<MealType, List<RecipeMatch>> candidates) {
        String found = candidates.entrySet().stream()
                .map(meal -> meal.getKey() + " " + meal.getValue().size())
                .collect(Collectors.joining(", "));
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                "No plan from a single store follows the rules. Recipes found: " + found);
    }
}
