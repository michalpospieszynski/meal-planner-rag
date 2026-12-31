package pl.mpospieszynski.mealplanner.catalog;

import java.math.BigDecimal;
import java.util.Map;

/** Gdy waga mililitra lub sztuki to {@code null}, jest nieznana. {@code micronutrients} pomija nieznane wartości. */
record IngredientNutrition(
        Nutrition per100Grams,
        Map<Micronutrient, Double> micronutrients,
        BigDecimal gramsPerMillilitre,
        BigDecimal gramsPerPiece) {

    /** Zwraca {@code null}, gdy ilości nie da się przeliczyć na gramy. */
    Nutrition of(BigDecimal amount, Unit unit) {
        Double hundreds = hundredsOfGrams(amount, unit);
        return hundreds == null ? null : per100Grams.times(hundreds);
    }

    /** Zwraca {@code null}, gdy wartość jest nieznana albo ilości nie da się przeliczyć na gramy. */
    Double of(Micronutrient micronutrient, BigDecimal amount, Unit unit) {
        Double hundreds = hundredsOfGrams(amount, unit);
        Double per100Grams = micronutrients.get(micronutrient);
        return hundreds == null || per100Grams == null ? null : (Double) (per100Grams * hundreds);
    }

    private Double hundredsOfGrams(BigDecimal amount, Unit unit) {
        BigDecimal gramsPerUnit = switch (unit) {
            case GRAM -> BigDecimal.ONE;
            case MILLILITRE -> gramsPerMillilitre;
            case PIECE -> gramsPerPiece;
        };
        return gramsPerUnit == null ? null : (Double) (amount.multiply(gramsPerUnit).doubleValue() / 100);
    }
}
