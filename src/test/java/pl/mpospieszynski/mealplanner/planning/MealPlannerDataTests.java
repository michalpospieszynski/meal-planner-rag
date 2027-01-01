package pl.mpospieszynski.mealplanner.planning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Product;
import pl.mpospieszynski.mealplanner.catalog.Recipe;
import pl.mpospieszynski.mealplanner.catalog.RecipeIngredient;
import pl.mpospieszynski.mealplanner.catalog.RecipeMatch;
import pl.mpospieszynski.mealplanner.catalog.Store;
import pl.mpospieszynski.mealplanner.catalog.Unit;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Układa plany z prawdziwych plików, licząc tylko resztki, i sprawdza je obliczeniami niezależnymi od algorytmu. */
class MealPlannerDataTests {

    private static final int PEOPLE = 2;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @ParameterizedTest
    @EnumSource(Store.class)
    void findsBestPlanForOneDay(Store store) {
        PlanRequest request = request(1, store);
        double optimum = Double.MAX_VALUE;
        for (Recipe breakfast : recipes(request, MealType.BREAKFAST)) {
            for (Recipe lunch : recipes(request, MealType.LUNCH)) {
                for (Recipe dinner : recipes(request, MealType.DINNER)) {
                    List<Recipe> day = List.of(breakfast, lunch, dinner);
                    if (followsRules(day, 1, request.products())) {
                        optimum = Math.min(optimum, waste(day, request.products()));
                    }
                }
            }
        }

        MealPlan plan = new MealPlanner(0, 2, 1, 1, 1).plan(request).orElseThrow();

        assertThat(plan.wastedPackages()).isEqualTo(optimum, within(1e-6));
    }

    @ParameterizedTest
    @CsvSource({"3, LIDL, 3", "3, BIEDRONKA, 3", "7, LIDL, 3", "7, BIEDRONKA, 3", "7, LIDL, 4", "7, BIEDRONKA, 4"})
    void longerPlansFollowRules(int days, Store store, int mealsPerDay) {
        PlanRequest request = request(days, store, mealsPerDay == 4 ? EnumSet.allOf(MealType.class) : MealType.MAIN_MEALS);

        long start = System.nanoTime();
        MealPlan plan = new MealPlanner(0, 2, 1, 1, 1).plan(request).orElseThrow();
        System.out.printf("PLAN %d dni, %s: resztki %.2f, %d ms, %s%n", days, store, plan.wastedPackages(),
                (System.nanoTime() - start) / 1_000_000,
                plan.meals().stream().map(meal -> meal.recipe().title()).toList());

        List<Recipe> recipes = plan.meals().stream().map(MealPlan.Meal::recipe).toList();
        assertThat(plan.meals()).hasSize(days * mealsPerDay)
                .allMatch(meal -> meal.recipe().mealTypes().contains(meal.type()));
        assertThat(followsRules(recipes, days, request.products())).isTrue();
        assertThat(plan.repeatedIngredients()).isEmpty();
        assertThat(plan.wastedPackages()).isEqualTo(waste(recipes, request.products()), within(1e-6));
    }

    /**
     * Zakupy wolno podzielić dopiero, gdy żaden sklep nie wystarcza, więc algorytm nie może przeoczyć planu z jednego.
     * Test usuwa losowe produkty i porównuje wynik ze sprawdzeniem wszystkich kombinacji.
     */
    @Test
    void neverMissesPlanFromSingleStore() {
        Random random = new Random(1);
        int possible = 0;
        for (int i = 0; i < 60; i++) {
            PlanRequest full = request(1, Store.LIDL);
            List<Product> products = full.products().stream().filter(product -> random.nextInt(100) < 80).toList();
            Set<String> available = new HashSet<>(Set.of("woda"));
            products.forEach(product -> available.add(product.ingredient()));
            Map<MealType, List<RecipeMatch>> candidates = new EnumMap<>(MealType.class);
            full.candidates().forEach((type, recipes) -> {
                List<RecipeMatch> shuffled = new ArrayList<>(recipes);
                Collections.shuffle(shuffled, random);
                candidates.put(type, shuffled.subList(0, 6));
            });
            PlanRequest request = new PlanRequest(
                    1, PEOPLE, candidates, Store.LIDL, products, full.products(), List.of(), List.of(), null, Map.of(), Set.of());

            boolean exists = anyDayFollowsRules(request, available);

            assertThat(new MealPlanner(0.2, 2, 1, 1, 1).plan(request)
                    .filter(plan -> plan.repeatedIngredients().isEmpty()).isPresent()).isEqualTo(exists);
            possible += exists ? 1 : 0;
        }
        // Zbiór ma sens tylko, gdy zawiera oba przypadki.
        assertThat(possible).isBetween(10, 50);
    }

    private static boolean anyDayFollowsRules(PlanRequest request, Set<String> available) {
        for (Recipe breakfast : recipes(request, MealType.BREAKFAST)) {
            for (Recipe lunch : recipes(request, MealType.LUNCH)) {
                for (Recipe dinner : recipes(request, MealType.DINNER)) {
                    List<Recipe> day = List.of(breakfast, lunch, dinner);
                    if (day.stream().flatMap(recipe -> recipe.ingredients().stream())
                                    .allMatch(ingredient -> available.contains(ingredient.name()))
                            && followsRules(day, 1, request.products())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Test
    void sameDataGivesSamePlan() {
        assertThat(new MealPlanner(0, 2, 1, 1, 1).plan(request(3, Store.LIDL))).isEqualTo(new MealPlanner(0, 2, 1, 1, 1).plan(request(3, Store.LIDL)));
    }

    /** Zakłada tyle samo posiłków każdego dnia, dzień po dniu. */
    private static boolean followsRules(List<Recipe> recipes, int days, List<Product> products) {
        Set<String> limited = new HashSet<>();
        products.stream().filter(p -> !p.durable() && !p.staple()).forEach(p -> limited.add(p.ingredient()));
        Map<String, Integer> inPlan = new HashMap<>();
        int perDay = recipes.size() / days;
        for (int day = 0; day < days; day++) {
            Map<String, Integer> onDay = new HashMap<>();
            for (Recipe recipe : recipes.subList(day * perDay, (day + 1) * perDay)) {
                recipe.ingredients().stream().map(RecipeIngredient::name).filter(limited::contains).distinct()
                        .forEach(name -> {
                            onDay.merge(name, 1, Integer::sum);
                            inPlan.merge(name, 1, Integer::sum);
                        });
            }
            if (onDay.values().stream().anyMatch(meals -> meals > 1)) {
                return false;
            }
        }
        int maxPerPlan = 2 * ((days + 2) / 3);
        return new HashSet<>(recipes).size() == recipes.size()
                && inPlan.values().stream().allMatch(meals -> meals <= maxPerPlan);
    }

    private static double waste(List<Recipe> recipes, List<Product> products) {
        double waste = 0;
        for (Product product : products) {
            if (!product.durable()) {
                double used = recipes.stream().flatMap(recipe -> recipe.ingredients().stream()
                                .filter(ingredient -> ingredient.name().equals(product.ingredient()))
                                .map(ingredient -> product.toPackageUnit(ingredient.amount(), ingredient.unit()).doubleValue()
                                        * PEOPLE / recipe.servings()))
                        .mapToDouble(Double::doubleValue).sum() / product.packageAmount().doubleValue();
                waste += Math.ceil(used - 1e-9) - used;
            }
        }
        return waste;
    }

    private static PlanRequest request(int days, Store store) {
        return request(days, store, MealType.MAIN_MEALS);
    }

    private static PlanRequest request(int days, Store store, Set<MealType> meals) {
        Map<String, JsonNode> ingredients = new HashMap<>();
        read("ingredients").forEach(node -> ingredients.put(node.get("name").asString(), node));
        List<Product> products = new ArrayList<>();
        for (JsonNode node : read("products")) {
            if (node.get("store").asString().equals(store.name())) {
                JsonNode ingredient = ingredients.get(node.get("ingredient").asString());
                products.add(new Product(store, node.get("ingredient").asString(), node.get("name").asString(),
                        decimal(node.get("packageAmount")), Unit.valueOf(node.get("packageUnit").asString()),
                        ingredient.has("gramsPerPiece") ? decimal(ingredient.get("gramsPerPiece")) : null, null,
                        node.get("durable").asBoolean(), ingredient.has("staple")));
            }
        }
        Map<MealType, List<RecipeMatch>> candidates = new EnumMap<>(MealType.class);
        long id = 0;
        for (JsonNode node : read("recipes")) {
            Set<MealType> types = EnumSet.noneOf(MealType.class);
            node.get("mealTypes").forEach(type -> types.add(MealType.valueOf(type.asString())));
            List<RecipeIngredient> used = new ArrayList<>();
            node.get("ingredients").forEach(item -> used.add(new RecipeIngredient(item.get("name").asString(),
                    decimal(item.get("amount")), Unit.valueOf(item.get("unit").asString()), null, null)));
            Recipe recipe = new Recipe(++id, node.get("title").asString(), "", node.get("totalTimeMinutes").asInt(),
                    node.get("servings").asInt(), types, used);
            types.stream().filter(meals::contains).forEach(type -> candidates.computeIfAbsent(type, key -> new ArrayList<>()).add(new RecipeMatch(recipe, 0, List.of())));
        }
        return new PlanRequest(days, PEOPLE, candidates, store, products, List.of(), List.of());
    }

    private static List<Recipe> recipes(PlanRequest request, MealType type) {
        return request.candidates().get(type).stream().map(RecipeMatch::recipe).toList();
    }

    private static JsonNode read(String name) {
        return JSON.readTree(Path.of("data", name + ".json").toFile());
    }

    private static BigDecimal decimal(JsonNode node) {
        return new BigDecimal(node.asString());
    }
}
