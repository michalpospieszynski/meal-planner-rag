package pl.mpospieszynski.mealplanner.planning;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Product;
import pl.mpospieszynski.mealplanner.catalog.Recipe;
import pl.mpospieszynski.mealplanner.catalog.RecipeMatch;
import pl.mpospieszynski.mealplanner.catalog.SharedIngredients;
import pl.mpospieszynski.mealplanner.catalog.Unit;

/**
 * Układa plan z małymi resztkami i przepisami dobrze pasującymi do zapytania, przeszukiwaniem lokalnym z wieloma startami (ADR 0008).
 * Przepisy się nie powtarzają. Produkt nietrwały, który nie jest podstawowy, może być najwyżej w jednym posiłku
 * dziennie i w dwóch na każde rozpoczęte 3 dni. Częstsze użycie, przepis z ostrzeżeniem o alergenie i danie ocenione
 * na minus są w planie tylko z konieczności.
 */
@Component
public class MealPlanner {

    /** Dla 3 dni wystarcza 1000, ale plan na 7 dni przy 10 000 ma wyraźnie mniej resztek. */
    private static final int STARTS = 10_000;

    /** Stałe ziarno: te same dane dają ten sam plan. */
    private static final long SEED = 1;

    /** Mniejsza zmiana może być błędem zaokrąglenia przy dużych karach, a nie poprawą. */
    private static final double MIN_IMPROVEMENT = 1e-4;

    private final double positionCost;

    private final double nutritionCost;

    private final double likedBonus;

    private final double elsewhereCost;

    private final double ownBonus;

    /**
     * {@code positionCost}: ile opakowań resztek jest warte jedno miejsce wyżej w wynikach wyszukiwania.
     * {@code nutritionCost}: ile opakowań resztek jest wart dzień, w którym jedna z wartości mija się z celem o 100%.
     * {@code likedBonus}: ile opakowań resztek jest warte danie ocenione na plus.
     * {@code elsewhereCost}: ile opakowań resztek kosztuje składnik, którego nie ma żaden sklep.
     * {@code ownBonus}: ile opakowań resztek jest warte danie, które dodał użytkownik.
     */
    MealPlanner(
            @Value("${mealplanner.planning.position-cost}") double positionCost,
            @Value("${mealplanner.planning.nutrition-cost}") double nutritionCost,
            @Value("${mealplanner.planning.liked-bonus}") double likedBonus,
            @Value("${mealplanner.planning.elsewhere-cost}") double elsewhereCost,
            @Value("${mealplanner.planning.own-bonus}") double ownBonus) {
        this.positionCost = positionCost;
        this.nutritionCost = nutritionCost;
        this.likedBonus = likedBonus;
        this.elsewhereCost = elsewhereCost;
        this.ownBonus = ownBonus;
    }

    /** Miejsce w planie i przepisy, które mogą je zająć. */
    private record Slot(int day, MealType type, List<PlannedRecipe> options) {
    }

    private record Solution(PlannedRecipe[] recipes, double cost) {
    }

    /**
     * Zwraca pusty wynik, gdy z podanych przepisów i produktów nie udało się ułożyć planu bez powtarzania przepisów.
     * Plan z {@link MealPlan#repeatedIngredients()} też jest wynikiem, ale tylko wtedy, gdy nie znalazł się lepszy.
     */
    Optional<MealPlan> plan(PlanRequest request) {
        Map<String, Integer> productNumbers = new HashMap<>();
        for (int i = 0; i < request.products().size(); i++) {
            if (productNumbers.put(request.products().get(i).ingredient(), i) != null) {
                throw new IllegalArgumentException(
                        "More than one product for " + request.products().get(i).ingredient());
            }
        }
        Map<Long, Integer> recipeNumbers = new HashMap<>();
        Map<MealType, List<PlannedRecipe>> options = new EnumMap<>(MealType.class);
        request.candidates().forEach((type, candidates) -> {
            List<PlannedRecipe> available = new ArrayList<>();
            for (int position = 0; position < candidates.size(); position++) {
                RecipeMatch candidate = candidates.get(position);
                int number = recipeNumbers.computeIfAbsent(candidate.recipe().id(), id -> recipeNumbers.size());
                double ownCost = position * positionCost + ratingCost(request.ratings().get(candidate.recipe().id()))
                        - (request.ownRecipes().contains(candidate.recipe().id()) ? ownBonus : 0);
                PlannedRecipe.of(number, ownCost, elsewhereCost, candidate, type, request, productNumbers)
                        .ifPresent(available::add);
            }
            options.put(type, available);
        });
        if (options.values().stream().anyMatch(List::isEmpty)) {
            return Optional.empty();
        }

        List<Slot> slots = new ArrayList<>();
        for (int day = 0; day < request.days(); day++) {
            for (Map.Entry<MealType, List<PlannedRecipe>> meal : options.entrySet()) {
                List<PlannedRecipe> recipes = keptOnly(request.kept(), day + 1, meal.getKey(), meal.getValue());
                if (recipes.isEmpty()) {
                    return Optional.empty();
                }
                slots.add(new Slot(day, meal.getKey(), recipes));
            }
        }
        double[] stock = new double[request.products().size()];
        List<StockItem> unusable = new ArrayList<>();
        for (StockItem item : request.pantry()) {
            Integer number = productNumbers.get(item.ingredient());
            BigDecimal amount = number == null
                    ? null
                    : request.products().get(number).toPackageUnit(item.amount(), item.unit());
            if (amount == null) {
                unusable.add(item);
            } else {
                stock[number] += amount.doubleValue() / request.products().get(number).packageAmount().doubleValue();
            }
        }
        Solution best = search(slots, request, stock, recipeNumbers.size());
        return Arrays.stream(best.recipes()).distinct().count() < best.recipes().length
                ? Optional.empty()
                : Optional.of(toPlan(best, slots, request, stock, unusable));
    }

    private double ratingCost(Boolean liked) {
        if (liked == null) {
            return 0;
        }
        return liked ? -likedBonus : PlanDraft.DISLIKED;
    }

    /** Gdy przepis na to miejsce jest ustalony, zostaje tylko on. Pusta lista oznacza, że nie da się go użyć. */
    private static List<PlannedRecipe> keptOnly(
            List<PlanRequest.KeptMeal> kept, int day, MealType type, List<PlannedRecipe> options) {
        return kept.stream()
                .filter(meal -> meal.day() == day && meal.type() == type)
                .findFirst()
                .map(meal -> options.stream()
                        .filter(option -> option.match().recipe().id() == meal.recipeId())
                        .toList())
                .orElse(options);
    }

    private static int maxPerPlan(int days) {
        return 2 * Math.ceilDiv(days, 3);
    }

    private Solution search(List<Slot> slots, PlanRequest request, double[] stock, int recipeCount) {
        int maxPerPlan = maxPerPlan(request.days());
        Random random = new Random(SEED);
        Solution best = null;
        // Gdy wybieramy jeden przepis, już pierwsza próba sprawdza wszystkie możliwości.
        int starts = slots.stream().filter(slot -> slot.options().size() > 1).count() > 1 ? STARTS : 1;
        for (int start = 0; start < starts; start++) {
            PlanDraft draft = new PlanDraft(request, stock, recipeCount, maxPerPlan, nutritionCost);
            PlannedRecipe[] chosen = new PlannedRecipe[slots.size()];
            for (int i = 0; i < chosen.length; i++) {
                Slot slot = slots.get(i);
                chosen[i] = start == 0
                        ? cheapest(draft, slot, slot.options().getFirst())
                        : slot.options().get(random.nextInt(slot.options().size()));
                draft.add(chosen[i], slot.day());
            }
            improve(draft, slots, chosen);
            double cost = cost(slots, chosen, request, stock, recipeCount, maxPerPlan);
            if (best == null || cost < best.cost() - MIN_IMPROVEMENT) {
                best = new Solution(chosen, cost);
            }
        }
        return best;
    }

    /** Wymienia po jednym przepisie na tańszy, dopóki da się coś poprawić. */
    private static void improve(PlanDraft draft, List<Slot> slots, PlannedRecipe[] chosen) {
        boolean improved = true;
        while (improved) {
            improved = false;
            for (int i = 0; i < chosen.length; i++) {
                Slot slot = slots.get(i);
                draft.remove(chosen[i], slot.day());
                PlannedRecipe cheapest = cheapest(draft, slot, chosen[i]);
                improved |= cheapest != chosen[i];
                chosen[i] = cheapest;
                draft.add(cheapest, slot.day());
            }
        }
    }

    /** Przy równym koszcie zostaje {@code current}, a potem wygrywa przepis lepiej pasujący do zapytania. */
    private static PlannedRecipe cheapest(PlanDraft draft, Slot slot, PlannedRecipe current) {
        PlannedRecipe best = current;
        double bestCost = draft.costOfAdding(current, slot.day());
        for (PlannedRecipe option : slot.options()) {
            double cost = draft.costOfAdding(option, slot.day());
            if (cost < bestCost - MIN_IMPROVEMENT) {
                best = option;
                bestCost = cost;
            }
        }
        return best;
    }

    /** Liczy koszt od zera, bez błędów zaokrągleń nagromadzonych podczas wymian. */
    private double cost(
            List<Slot> slots,
            PlannedRecipe[] chosen,
            PlanRequest request,
            double[] stock,
            int recipeCount,
            int maxPerPlan) {
        PlanDraft draft = new PlanDraft(request, stock, recipeCount, maxPerPlan, nutritionCost);
        double cost = 0;
        for (int i = 0; i < chosen.length; i++) {
            cost += draft.costOfAdding(chosen[i], slots.get(i).day());
            draft.add(chosen[i], slots.get(i).day());
        }
        return cost;
    }

    /** {@code unusable} to zapasy, których nie da się przeliczyć na opakowania. Zostają w spiżarni bez zmian. */
    private static MealPlan toPlan(
            Solution solution, List<Slot> slots, PlanRequest request, double[] stock, List<StockItem> unusable) {
        List<Product> products = request.products();
        List<MealPlan.Meal> meals = new ArrayList<>();
        double[] used = new double[products.size()];
        for (int i = 0; i < slots.size(); i++) {
            PlannedRecipe recipe = solution.recipes()[i];
            meals.add(new MealPlan.Meal(slots.get(i).day() + 1, slots.get(i).type(),
                    recipe.match().recipe(), recipe.portions(), recipe.match().warnings()));
            recipe.usages().forEach(usage -> used[usage.product()] += usage.packages());
        }
        List<MealPlan.Purchase> shoppingList = new ArrayList<>();
        List<StockItem> leftovers = new ArrayList<>();
        List<StockItem> pantry = new ArrayList<>();
        List<StockItem> buyElsewhere = buyElsewhere(solution.recipes(), unusable, pantry);
        double wasted = 0;
        double unusedStock = 0;
        for (int i = 0; i < used.length; i++) {
            Product product = products.get(i);
            int packages = PlanDraft.packagesFor(used[i], stock[i]);
            if (packages > 0) {
                shoppingList.add(new MealPlan.Purchase(product, packages));
            }
            double leftover = Math.max(0, PlanDraft.leftover(used[i], stock[i]));
            addAmount(product.durable() ? pantry : leftovers, product.ingredient(), product.packageUnit(),
                    product.packageAmount().doubleValue() * leftover);
            wasted += product.durable() ? 0 : leftover;
            unusedStock += product.durable() ? 0 : stock[i];
        }
        // Koszt z wyszukiwania liczy zmianę względem pustego planu, w którym zostają całe zapasy.
        return new MealPlan(meals, shoppingList, buyElsewhere, sharedProducts(meals, products),
                repeatedIngredients(solution, slots, request), leftovers, pantry, wasted, solution.cost() + unusedStock);
    }

    /** Sumuje składniki spoza katalogu i odejmuje te, które są w domu. Niezużyte zapasy dopisuje do {@code pantry}. */
    private static List<StockItem> buyElsewhere(PlannedRecipe[] recipes, List<StockItem> unusable, List<StockItem> pantry) {
        record Key(String ingredient, Unit unit) {
        }
        Map<Key, Double> needed = new LinkedHashMap<>();
        for (PlannedRecipe recipe : recipes) {
            recipe.elsewhere().forEach(
                    item -> needed.merge(new Key(item.ingredient(), item.unit()), item.amount(), Double::sum));
        }
        for (StockItem item : unusable) {
            Key key = new Key(item.ingredient(), item.unit());
            double atHome = item.amount().doubleValue();
            double used = Math.min(atHome, needed.getOrDefault(key, 0.0));
            needed.computeIfPresent(key, (ignored, amount) -> amount - used);
            addAmount(pantry, item.ingredient(), item.unit(), atHome - used);
        }
        List<StockItem> toBuy = new ArrayList<>();
        needed.forEach((key, amount) -> addAmount(toBuy, key.ingredient(), key.unit(), amount));
        return toBuy;
    }

    /** Zaokrągla do 0,01 i pomija zero. */
    private static void addAmount(List<StockItem> items, String ingredient, Unit unit, double value) {
        BigDecimal amount = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
        if (amount.signum() > 0) {
            // Bez zapisu 1E+3 w odpowiedzi.
            items.add(new StockItem(ingredient, amount.scale() < 0 ? amount.setScale(0) : amount, unit));
        }
    }

    /** Składniki użyte częściej, niż pozwala reguła różnorodności, w kolejności gotowania. */
    private static List<String> repeatedIngredients(Solution solution, List<Slot> slots, PlanRequest request) {
        Map<Integer, List<Integer>> daysByProduct = new LinkedHashMap<>();
        for (int i = 0; i < slots.size(); i++) {
            int day = slots.get(i).day();
            solution.recipes()[i].usages().stream()
                    .filter(PlannedRecipe.Usage::limited)
                    .forEach(usage -> daysByProduct.computeIfAbsent(usage.product(), key -> new ArrayList<>()).add(day));
        }
        return daysByProduct.entrySet().stream()
                .filter(used -> used.getValue().size() > maxPerPlan(request.days())
                        || used.getValue().stream().anyMatch(
                                day -> Collections.frequency(used.getValue(), day) > PlanDraft.MAX_PER_DAY))
                .map(used -> request.products().get(used.getKey()).ingredient())
                .toList();
    }

    private static List<MealPlan.SharedProduct> sharedProducts(List<MealPlan.Meal> meals, List<Product> products) {
        Set<String> perishable = products.stream()
                .filter(product -> !product.durable())
                .map(Product::ingredient)
                .collect(Collectors.toSet());
        return SharedIngredients.find(meals.stream().map(MealPlan.Meal::recipe).toList(), perishable)
                .entrySet().stream()
                .map(shared -> new MealPlan.SharedProduct(
                        shared.getKey(), shared.getValue().stream().map(Recipe::title).toList()))
                .toList();
    }
}
