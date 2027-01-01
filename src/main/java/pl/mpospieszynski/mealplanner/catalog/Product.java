package pl.mpospieszynski.mealplanner.catalog;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Produkt ze sklepu razem z danymi składnika potrzebnymi do zakupów. {@code durable} po otwarciu trafia do spiżarni,
 * a {@code staple} może powtarzać się w planie. Gdy waga sztuki lub mililitra to {@code null}, jest nieznana.
 */
public record Product(
        Store store,
        String ingredient,
        String name,
        BigDecimal packageAmount,
        Unit packageUnit,
        BigDecimal gramsPerPiece,
        BigDecimal gramsPerMillilitre,
        boolean durable,
        boolean staple) {

    /** Przelicza ilość z przepisu na jednostkę opakowania. Zwraca {@code null}, gdy się nie da. */
    public BigDecimal toPackageUnit(BigDecimal amount, Unit unit) {
        if (unit == packageUnit) {
            return amount;
        }
        BigDecimal from = gramsPer(unit);
        BigDecimal to = gramsPer(packageUnit);
        return from == null || to == null ? null : amount.multiply(from).divide(to, 6, RoundingMode.HALF_UP);
    }

    private BigDecimal gramsPer(Unit unit) {
        return switch (unit) {
            case GRAM -> BigDecimal.ONE;
            case MILLILITRE -> gramsPerMillilitre;
            case PIECE -> gramsPerPiece;
        };
    }
}
