package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ProductTests {

    /** Sztuka waży 50 g, a mililitr 0,8 g. */
    @ParameterizedTest
    @CsvSource({
            "3, GRAM, GRAM, 3", "2, PIECE, GRAM, 100", "100, GRAM, PIECE, 2", "10, MILLILITRE, GRAM, 8",
            "8, GRAM, MILLILITRE, 10", "2, PIECE, MILLILITRE, 125"})
    void convertsThroughGrams(BigDecimal amount, Unit unit, Unit packageUnit, BigDecimal expected) {
        assertThat(product(packageUnit, new BigDecimal(50), new BigDecimal("0.8")).toPackageUnit(amount, unit))
                .isEqualByComparingTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"PIECE, GRAM", "GRAM, PIECE", "MILLILITRE, GRAM", "GRAM, MILLILITRE", "PIECE, MILLILITRE"})
    void unknownWeightCannotBeConverted(Unit unit, Unit packageUnit) {
        assertThat(product(packageUnit, null, null).toPackageUnit(BigDecimal.TEN, unit)).isNull();
    }

    private static Product product(Unit unit, BigDecimal gramsPerPiece, BigDecimal gramsPerMillilitre) {
        return new Product(Store.LIDL, "oliwa", "Oliwa", BigDecimal.TEN, unit, gramsPerPiece, gramsPerMillilitre, true, false);
    }
}
