package pl.mpospieszynski.mealplanner.planning;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Cel jednej osoby na cały dzień. Białko i błonnik to minimum w gramach, więc nadmiar nie jest błędem.
 * Pominięte białko to 50 g na każde 2000 kcal (rozporządzenie UE 1169/2011), a pominięty błonnik to 25 g (EFSA).
 */
record NutritionTarget(
        @NotNull @Min(1000) @Max(5000) Integer energyKcal,
        @Positive @Max(300) Integer protein,
        @Positive @Max(100) Integer fibre) {

    NutritionTarget {
        if (energyKcal != null) {
            protein = protein == null ? Math.max(1, energyKcal * 50 / 2000) : protein;
        }
        fibre = fibre == null ? 25 : fibre;
    }
}
