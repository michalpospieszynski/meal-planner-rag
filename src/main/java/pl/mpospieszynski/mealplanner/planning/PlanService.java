package pl.mpospieszynski.mealplanner.planning;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pl.mpospieszynski.mealplanner.catalog.IngredientService;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Micronutrient;
import pl.mpospieszynski.mealplanner.catalog.MicronutrientAmount;
import pl.mpospieszynski.mealplanner.catalog.Nutrition;
import pl.mpospieszynski.mealplanner.catalog.NutritionService;
import pl.mpospieszynski.mealplanner.catalog.Product;
import pl.mpospieszynski.mealplanner.catalog.ProductService;
import pl.mpospieszynski.mealplanner.catalog.Recipe;
import pl.mpospieszynski.mealplanner.catalog.RecipeMatch;
import pl.mpospieszynski.mealplanner.catalog.RecipeNutrition;
import pl.mpospieszynski.mealplanner.catalog.RecipeService;
import pl.mpospieszynski.mealplanner.catalog.Store;
import pl.mpospieszynski.mealplanner.rating.RatingService;

@Service
class PlanService {

    /** Tyle najlepiej pasujących przepisów na posiłek dostaje algorytm. Więcej to mniej resztek, ale gorsze dopasowanie. */
    private static final int CANDIDATES_PER_MEAL = 20;

    private final RecipeService recipeService;
    private final IngredientService ingredientService;
    private final ProductService productService;
    private final NutritionService nutritionService;
    private final RatingService ratingService;
    private final MealPlanner mealPlanner;

    PlanService(
            RecipeService recipeService,
            IngredientService ingredientService,
            ProductService productService,
            NutritionService nutritionService,
            RatingService ratingService,
            MealPlanner mealPlanner) {
        this.recipeService = recipeService;
        this.ingredientService = ingredientService;
        this.productService = productService;
        this.nutritionService = nutritionService;
        this.ratingService = ratingService;
        this.mealPlanner = mealPlanner;
    }

    /**
     * Najpierw układa plan osobno dla każdego sklepu i wybiera tańszy, czyli ten z mniejszą liczbą ostrzeżeń, a potem
     * z mniejszymi resztkami i lepszym dopasowaniem. Dopiero gdy żaden sklep nie wystarcza, dzieli zakupy na dwa.
     * Gdy i to nie pomaga, zwraca plan, który najmniej łamie regułę różnorodności.
     */
    StorePlan plan(long userId, NewPlan request) {
        Map<MealType, List<RecipeMatch>> candidates = findCandidates(userId, request);
        return findBest(userId, request, candidates, List.of(Store.values()), List.of())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                        "Too few different recipes, even with two stores. Recipes found: " + count(candidates)));
    }

    /**
     * Zmienia przepis w jednym miejscu, a resztę planu i główny sklep zostawia. Przepisy wyszukuje od nowa,
     * więc nowy spełnia wszystkie ograniczenia prośby, a zostawione są sprawdzane jeszcze raz.
     */
    StorePlan swap(long userId, MealSwap swap) {
        NewPlan request = swap.request();
        Map<MealSwap.Place, Long> recipes = recipesByPlace(swap);
        Set<Long> rejected = new HashSet<>(swap.rejectedRecipeIds());
        rejected.add(recipes.remove(swap.swap()));

        Map<MealType, List<RecipeMatch>> candidates = findCandidates(userId, request);
        candidates.replaceAll((meal, matches) -> matches.stream()
                .filter(match -> !rejected.contains(match.recipe().id()))
                .toList());
        List<PlanRequest.KeptMeal> kept = new ArrayList<>();
        recipes.forEach((place, recipeId) -> {
            if (candidates.get(place.type()).stream().noneMatch(match -> match.recipe().id() == recipeId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Recipe " + recipeId + " does not match the request, make a new plan");
            }
            kept.add(new PlanRequest.KeptMeal(place.day(), place.type(), recipeId));
        });
        return findBest(userId, request, candidates, List.of(swap.store()), kept)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                        "No other recipe fits this meal. Recipes checked: " + count(candidates)));
    }

    /** Sprawdza, że plan ma po jednym przepisie na każdy posiłek z prośby. */
    private static Map<MealSwap.Place, Long> recipesByPlace(MealSwap swap) {
        Map<MealSwap.Place, Long> recipes = new LinkedHashMap<>();
        swap.meals().forEach(meal -> recipes.put(meal.place(), meal.recipeId()));
        Set<MealSwap.Place> expected = new HashSet<>();
        for (int day = 1; day <= swap.request().days(); day++) {
            for (MealType meal : swap.request().meals()) {
                expected.add(new MealSwap.Place(day, meal));
            }
        }
        if (swap.meals().size() != expected.size() || !recipes.keySet().equals(expected)
                || !expected.contains(swap.swap())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Meals must contain every requested meal once, and swap must be one of them");
        }
        return recipes;
    }

    private Map<MealType, List<RecipeMatch>> findCandidates(long userId, NewPlan request) {
        List<MealType> meals = List.copyOf(request.meals());
        List<List<RecipeMatch>> found = recipeService.search(
                userId, request.query(), meals.stream().map(request::filterFor).toList(), CANDIDATES_PER_MEAL);
        Map<MealType, List<RecipeMatch>> candidates = new EnumMap<>(MealType.class);
        for (int index = 0; index < meals.size(); index++) {
            candidates.put(meals.get(index), found.get(index));
        }
        return candidates;
    }

    /** Dwa sklepy próbuje tylko wtedy, gdy żaden z {@code mainStores} sam nie wystarcza. */
    private Optional<StorePlan> findBest(
            long userId,
            NewPlan request,
            Map<MealType, List<RecipeMatch>> candidates,
            List<Store> mainStores,
            List<PlanRequest.KeptMeal> kept) {
        List<StockItem> pantry = request.pantry().stream()
                .map(item -> new StockItem(
                        ingredientService.getByNameOrAlias(item.ingredient()).name(), item.amount(), item.unit()))
                .toList();
        Map<Store, List<Product>> products = new EnumMap<>(Store.class);
        for (Store store : Store.values()) {
            products.put(store, productService.findByStore(store));
        }

        List<Product> catalogue = products.values().stream().flatMap(List::stream).toList();
        NutritionGoal goal = goal(request, candidates);
        Map<Long, Boolean> ratings = ratingService.findByRecipe(userId);
        Set<Long> ownRecipes = recipeService.findOwnIds(userId);
        List<StorePlan> plans = new ArrayList<>();
        for (Store main : mainStores) {
            mealPlanner.plan(new PlanRequest(
                            request.days(), request.people(), candidates, main, products.get(main), catalogue, pantry, kept, goal,
                            ratings, ownRecipes))
                    .ifPresent(plan -> plans.add(new StorePlan(main, null, plan, null)));
        }
        if (plans.stream().noneMatch(found -> found.plan().repeatedIngredients().isEmpty())) {
            for (Store main : mainStores) {
                products.forEach((second, secondProducts) -> {
                    if (main != second) {
                        List<Product> available = withMissing(products.get(main), secondProducts);
                        mealPlanner.plan(new PlanRequest(
                                        request.days(), request.people(), candidates, main, available, catalogue, pantry, kept, goal,
                                        ratings, ownRecipes))
                                .ifPresent(plan -> plans.add(new StorePlan(main, second, plan, null)));
                    }
                });
            }
        }
        return plans.stream()
                .min(Comparator.comparingDouble(result -> result.plan().cost()))
                .map(best -> new StorePlan(best.store(), best.secondStore(), best.plan(), nutrition(best.plan())));
    }

    private NutritionGoal goal(NewPlan request, Map<MealType, List<RecipeMatch>> candidates) {
        if (request.targets().stream().allMatch(Objects::isNull)) {
            return null;
        }
        return new NutritionGoal(request.targets(), request.meals(), nutritionService.calculate(candidates.values().stream()
                .flatMap(List::stream)
                .map(RecipeMatch::recipe)
                .toList()));
    }

    private List<DayNutrition> nutrition(MealPlan plan) {
        List<Recipe> recipes = plan.meals().stream().map(MealPlan.Meal::recipe).toList();
        Map<Long, RecipeNutrition> byRecipe = nutritionService.calculate(recipes);
        Map<Long, Map<Micronutrient, MicronutrientAmount>> micronutrients =
                nutritionService.calculateMicronutrients(recipes);
        Map<Integer, List<MealPlan.Meal>> byDay =
                plan.meals().stream().collect(Collectors.groupingBy(MealPlan.Meal::day, TreeMap::new, Collectors.toList()));
        List<DayNutrition> days = new ArrayList<>();
        byDay.forEach((day, planned) -> {
            Map<MealType, DayNutrition.Meal> meals = new EnumMap<>(MealType.class);
            List<Nutrition> total = Collections.nCopies(planned.getFirst().portions().size(), Nutrition.ZERO);
            for (MealPlan.Meal meal : planned) {
                RecipeNutrition recipe = byRecipe.get(meal.recipe().id());
                List<Nutrition> eaten = recipe.perServing() == null
                        ? null
                        : meal.portions().stream().map(recipe.perServing()::times).toList();
                meals.put(meal.type(), new DayNutrition.Meal(rounded(eaten), recipe.missingIngredients()));
                total = total == null || eaten == null ? null : sum(total, eaten);
            }
            days.add(new DayNutrition(day, rounded(total), micronutrients(planned, micronutrients), meals));
        });
        return days;
    }

    private static List<DayNutrition.DayMicronutrient> micronutrients(
            List<MealPlan.Meal> planned, Map<Long, Map<Micronutrient, MicronutrientAmount>> byRecipe) {
        return Arrays.stream(Micronutrient.values()).map(micronutrient -> {
            double[] people = new double[planned.getFirst().portions().size()];
            Set<String> missing = new LinkedHashSet<>();
            for (MealPlan.Meal meal : planned) {
                MicronutrientAmount amount = byRecipe.get(meal.recipe().id()).get(micronutrient);
                for (int person = 0; person < people.length; person++) {
                    people[person] += amount.value() * meal.portions().get(person);
                }
                missing.addAll(amount.missingIngredients());
            }
            return new DayNutrition.DayMicronutrient(
                    micronutrient,
                    micronutrient.unit(),
                    micronutrient.dailyIntake(),
                    Arrays.stream(people).mapToObj(value -> Math.round(value * 10) / 10.0).toList(),
                    List.copyOf(missing));
        }).toList();
    }

    private static List<Nutrition> sum(List<Nutrition> first, List<Nutrition> second) {
        return IntStream.range(0, first.size()).mapToObj(person -> first.get(person).plus(second.get(person))).toList();
    }

    private static List<Nutrition> rounded(List<Nutrition> people) {
        return people == null ? null : people.stream().map(Nutrition::rounded).toList();
    }

    /** Produkty głównego sklepu i te z drugiego, których w głównym nie ma. */
    private static List<Product> withMissing(List<Product> mainProducts, List<Product> secondProducts) {
        Set<String> inMain = mainProducts.stream().map(Product::ingredient).collect(Collectors.toSet());
        return Stream.concat(
                        mainProducts.stream(),
                        secondProducts.stream().filter(product -> !inMain.contains(product.ingredient())))
                .toList();
    }

    private static String count(Map<MealType, List<RecipeMatch>> candidates) {
        return candidates.entrySet().stream()
                .map(meal -> meal.getKey() + " " + meal.getValue().size())
                .collect(Collectors.joining(", "));
    }
}
