package pl.mpospieszynski.mealplanner.planning;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Nutrition;
import pl.mpospieszynski.mealplanner.catalog.RecipeNutrition;

/**
 * Cele dzienne osób i wartości porcji przepisów, z kluczem id. Wszyscy jedzą te same dania, ale każdy swoją porcję.
 * Każdy posiłek ma stałą część celu, więc plan samych kolacji nie próbuje zmieścić w nich całego dnia. Porcja rośnie lub
 * maleje do energii swojego posiłku, w granicach, w których danie nadal da się zjeść. Osoba bez celu ({@code null})
 * i przepis o nieznanych wartościach zostają przy zwykłej porcji, a nieznane wartości liczą się jak zero.
 */
record NutritionGoal(List<NutritionTarget> targets, Map<Long, RecipeNutrition> recipes) {

    /** Założenie projektu: obiad jest największy. Razem daje to cały dzień. */
    private static final Map<MealType, Double> MEAL_SHARES =
            Map.of(MealType.BREAKFAST, 0.25, MealType.LUNCH, 0.4, MealType.DINNER, 0.35);

    static final double MIN_PORTION = 0.75;
    static final double MAX_PORTION = 1.5;

    /** Porcje co 0,05, żeby ilości dało się odmierzyć. */
    private static final double PORTION_STEPS = 20;

    /** Porcje kolejnych osób. */
    List<Double> portions(long recipeId, MealType meal) {
        double energy = perServing(recipeId).energyKcal();
        return targets.stream().map(target -> target == null ? 1.0 : portion(target, energy, meal)).toList();
    }

    private static double portion(NutritionTarget target, double energy, MealType meal) {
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

    /** Części celów, które przypadają na {@code meals}, tylko dla osób z celem. */
    List<DayGoal> forMeals(Collection<MealType> meals) {
        double share = meals.stream().mapToDouble(MEAL_SHARES::get).sum();
        return targets.stream()
                .filter(Objects::nonNull)
                .map(target -> new DayGoal(
                        target.energyKcal() * share, target.protein() * share, target.fibre() * share))
                .toList();
    }

    /** Wartości porcji osób z celem, w kolejności z {@link #forMeals}. */
    List<Nutrition> eaten(long recipeId, List<Double> portions) {
        Nutrition perServing = perServing(recipeId);
        return IntStream.range(0, targets.size())
                .filter(person -> targets.get(person) != null)
                .mapToObj(person -> perServing.times(portions.get(person)))
                .toList();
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
