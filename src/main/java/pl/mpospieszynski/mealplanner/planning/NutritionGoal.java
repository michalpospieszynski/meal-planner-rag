package pl.mpospieszynski.mealplanner.planning;

import java.util.Collection;
import java.util.Map;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Nutrition;
import pl.mpospieszynski.mealplanner.catalog.RecipeNutrition;

/**
 * Cel dzienny i wartości porcji przepisów, z kluczem id. Każdy posiłek ma stałą część celu, więc plan samych kolacji
 * nie próbuje zmieścić w nich całego dnia. Porcja przepisu rośnie lub maleje do energii swojego posiłku, w granicach,
 * w których danie nadal da się zjeść. Przepis o nieznanych wartościach zostaje przy zwykłej porcji i liczy się jak zero.
 */
record NutritionGoal(NutritionTarget target, Map<Long, RecipeNutrition> recipes) {

    /** Założenie projektu: obiad jest największy. Razem daje to cały dzień. */
    private static final Map<MealType, Double> MEAL_SHARES =
            Map.of(MealType.BREAKFAST, 0.25, MealType.LUNCH, 0.4, MealType.DINNER, 0.35);

    static final double MIN_PORTION = 0.75;
    static final double MAX_PORTION = 1.5;

    /** Porcje co 0,05, żeby ilości dało się odmierzyć. */
    private static final double PORTION_STEPS = 20;

    double portion(long recipeId, MealType meal) {
        double energy = perServing(recipeId).energyKcal();
        if (energy <= 0) {
            return 1;
        }
        double ideal = target.energyKcal() * MEAL_SHARES.get(meal) / energy;
        return Math.round(Math.clamp(ideal, MIN_PORTION, MAX_PORTION) * PORTION_STEPS) / PORTION_STEPS;
    }

    Nutrition perServing(long recipeId) {
        RecipeNutrition nutrition = recipes.get(recipeId);
        return nutrition == null || nutrition.perServing() == null ? Nutrition.ZERO : nutrition.perServing();
    }

    /** Część celu dziennego, która przypada na {@code meals}. */
    DayGoal forMeals(Collection<MealType> meals) {
        double share = meals.stream().mapToDouble(MEAL_SHARES::get).sum();
        return new DayGoal(target.energyKcal() * share, target.protein() * share, target.fibre() * share);
    }

    /** Policzony raz na plan, bo algorytm sprawdza odchylenie miliony razy. */
    record DayGoal(double energyKcal, double protein, double fibre) {

        /** Względny błąd energii w obie strony oraz względne braki białka i błonnika. Zero to dzień zgodny z celem. */
        double deviation(double eatenEnergyKcal, double eatenProtein, double eatenFibre) {
            return Math.abs(eatenEnergyKcal / energyKcal - 1)
                    + Math.max(0, 1 - eatenProtein / protein)
                    + Math.max(0, 1 - eatenFibre / fibre);
        }
    }
}
