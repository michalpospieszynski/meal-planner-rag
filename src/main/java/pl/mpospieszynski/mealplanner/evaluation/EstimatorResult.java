package pl.mpospieszynski.mealplanner.evaluation;

import java.util.Set;
import java.util.TreeSet;
import pl.mpospieszynski.mealplanner.catalog.Allergen;
import pl.mpospieszynski.mealplanner.catalog.FoodGroup;
import pl.mpospieszynski.mealplanner.catalog.IngredientDetails;
import pl.mpospieszynski.mealplanner.catalog.IngredientEstimate;
import pl.mpospieszynski.mealplanner.catalog.NewNutrition;

/** Szacunek jednego składnika obok danych z plików. {@code estimate} to {@code null}, gdy model nie dał wiarygodnej odpowiedzi. */
record EstimatorResult(IngredientDetails expected, NewNutrition nutrition, IngredientEstimate estimate) {

    /** Najgroźniejsza pomyłka: alergik zobaczy danie, choć z ostrzeżeniem. */
    Set<Allergen> missedAllergens() {
        return minus(expected.allergens(), estimate.allergens());
    }

    /** Alergen zależny od producenta nie jest pomyłką. */
    Set<Allergen> extraAllergens() {
        return minus(minus(estimate.allergens(), expected.allergens()), expected.possibleAllergens());
    }

    Set<FoodGroup> missedGroups() {
        return minus(expected.foodGroups(), estimate.foodGroups());
    }

    Set<FoodGroup> extraGroups() {
        return minus(estimate.foodGroups(), expected.foodGroups());
    }

    /** Różnica najwyżej 20% albo 20 kcal w 100 g. */
    boolean energyIsClose() {
        double energy = nutrition.energyKcal().doubleValue();
        return Math.abs(energy - estimate.nutrition().energyKcal().doubleValue()) <= Math.max(20, 0.2 * energy);
    }

    /** Różnica najwyżej 30%, bo tyle różnią się między sobą warzywa. */
    boolean pieceIsClose() {
        if (expected.gramsPerPiece() == null || estimate.gramsPerPiece() == null) {
            return false;
        }
        double grams = expected.gramsPerPiece().doubleValue();
        return Math.abs(grams - estimate.gramsPerPiece().doubleValue()) <= 0.3 * grams;
    }

    private static <E extends Enum<E>> Set<E> minus(Set<E> from, Set<E> removed) {
        Set<E> left = new TreeSet<>(from);
        left.removeAll(removed);
        return left;
    }
}
