package pl.mpospieszynski.mealplanner.description;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pl.mpospieszynski.mealplanner.catalog.IngredientService;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Product;
import pl.mpospieszynski.mealplanner.catalog.ProductService;
import pl.mpospieszynski.mealplanner.catalog.Recipe;
import pl.mpospieszynski.mealplanner.catalog.RecipeIngredient;
import pl.mpospieszynski.mealplanner.catalog.RecipeService;
import pl.mpospieszynski.mealplanner.catalog.Store;
import pl.mpospieszynski.mealplanner.description.PlanDescriber.Sentence;

/** Opis jest dodatkiem: gdy model dwa razy się pomyli, plan zostaje bez opisu, zamiast z błędnym. */
@Service
class DescriptionService {

    private static final Logger LOG = LoggerFactory.getLogger(DescriptionService.class);

    static final int MAX_ATTEMPTS = 2;

    private static final Map<MealType, String> MEAL_NAMES =
            Map.of(MealType.BREAKFAST, "śniadanie", MealType.LUNCH, "obiad", MealType.DINNER, "kolacja");

    private final PlanDescriber planDescriber;
    private final RecipeService recipeService;
    private final IngredientService ingredientService;
    private final ProductService productService;

    DescriptionService(
            PlanDescriber planDescriber,
            RecipeService recipeService,
            IngredientService ingredientService,
            ProductService productService) {
        this.planDescriber = planDescriber;
        this.recipeService = recipeService;
        this.ingredientService = ingredientService;
        this.productService = productService;
    }

    PlanDescription describe(NewDescription request) {
        Map<Long, Recipe> planned = new LinkedHashMap<>();
        for (NewDescription.Meal meal : request.meals()) {
            planned.computeIfAbsent(meal.recipeId(), id -> recipeService.findById(id).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown recipe " + id)));
        }
        DescriptionChecker checker = new DescriptionChecker(
                planned, recipeService.findTitles(), ingredientService.findNamesByNameOrAlias());
        String facts = facts(request.meals(), planned);

        List<String> problems = List.of();
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            List<Sentence> sentences = planDescriber.describe(facts, problems);
            problems = checker.findProblems(sentences);
            if (problems.isEmpty()) {
                return new PlanDescription(sentences, attempt);
            }
            LOG.warn("Rejected plan description, attempt {}: {}", attempt, problems);
        }
        return new PlanDescription(List.of(), MAX_ATTEMPTS);
    }

    private String facts(List<NewDescription.Meal> meals, Map<Long, Recipe> planned) {
        String dishes = meals.stream()
                .sorted(Comparator.comparing(NewDescription.Meal::day).thenComparing(NewDescription.Meal::type))
                .map(meal -> {
                    Recipe recipe = planned.get(meal.recipeId());
                    return "- dzień " + meal.day() + ", " + MEAL_NAMES.get(meal.type()) + ", id " + recipe.id() + ": "
                            + recipe.title() + " (" + recipe.ingredients().stream()
                                    .map(RecipeIngredient::name).collect(Collectors.joining(", ")) + ")";
                })
                .collect(Collectors.joining("\n"));
        String shared = sharedPerishables(planned).entrySet().stream()
                .map(product -> "- " + product.getKey() + ": id " + product.getValue().stream()
                        .map(String::valueOf).collect(Collectors.joining(", ")))
                .collect(Collectors.joining("\n"));
        return "Plan:\n" + dishes + "\n\nNietrwałe produkty użyte w kilku daniach:\n" + (shared.isEmpty() ? "- brak" : shared);
    }

    /** Liczy je kod, a nie model. Trwałych, np. soli, nie trzeba szybko zużywać, więc nie są warte wzmianki. */
    private Map<String, Set<Long>> sharedPerishables(Map<Long, Recipe> planned) {
        Set<String> perishable = Stream.of(Store.values())
                .flatMap(store -> productService.findByStore(store).stream())
                .filter(product -> !product.durable())
                .map(Product::ingredient)
                .collect(Collectors.toSet());
        Map<String, Set<Long>> recipesByIngredient = new TreeMap<>();
        planned.values().forEach(recipe -> recipe.ingredients().stream()
                .filter(ingredient -> perishable.contains(ingredient.name()))
                .forEach(ingredient -> recipesByIngredient
                        .computeIfAbsent(ingredient.name(), name -> new TreeSet<>())
                        .add(recipe.id())));
        recipesByIngredient.values().removeIf(recipes -> recipes.size() < 2);
        return recipesByIngredient;
    }
}
