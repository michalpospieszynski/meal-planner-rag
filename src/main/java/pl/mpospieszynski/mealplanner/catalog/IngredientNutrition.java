package pl.mpospieszynski.mealplanner.catalog;

import java.math.BigDecimal;

/** Gdy waga mililitra lub sztuki to {@code null}, jest nieznana. */
record IngredientNutrition(Nutrition per100Grams, BigDecimal gramsPerMillilitre, BigDecimal gramsPerPiece) {

    /** Zwraca {@code null}, gdy ilości nie da się przeliczyć na gramy. */
    Nutrition of(BigDecimal amount, Unit unit) {
        BigDecimal gramsPerUnit = switch (unit) {
            case GRAM -> BigDecimal.ONE;
            case MILLILITRE -> gramsPerMillilitre;
            case PIECE -> gramsPerPiece;
        };
        return gramsPerUnit == null ? null : per100Grams.times(amount.multiply(gramsPerUnit).doubleValue() / 100);
    }
}
