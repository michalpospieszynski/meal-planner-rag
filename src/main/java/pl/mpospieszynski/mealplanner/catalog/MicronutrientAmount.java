package pl.mpospieszynski.mealplanner.catalog;

import java.util.List;

/** {@code value} to co najmniej tyle, gdy {@code missingIngredients} wymienia składniki bez znanej wartości. */
public record MicronutrientAmount(double value, List<String> missingIngredients) {
}
