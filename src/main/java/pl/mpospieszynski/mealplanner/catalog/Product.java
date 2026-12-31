package pl.mpospieszynski.mealplanner.catalog;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Produkt ze sklepu razem z danymi składnika potrzebnymi do zakupów. {@code durable} po otwarciu trafia do spiżarni,
 * a {@code staple} może powtarzać się w planie. Gdy {@code gramsPerPiece} to {@code null}, waga sztuki jest nieznana.
 */
public record Product(
        Store store,
        String ingredient,
        String name,
        BigDecimal packageAmount,
        Unit packageUnit,
        BigDecimal gramsPerPiece,
        boolean durable,
        boolean staple) {

    /** Przelicza ilość z przepisu na jednostkę opakowania. Zwraca {@code null}, gdy się nie da. */
    public BigDecimal toPackageUnit(BigDecimal amount, Unit unit) {
        if (unit == packageUnit) {
            return amount;
        }
        if (gramsPerPiece == null) {
            return null;
        }
        if (unit == Unit.PIECE && packageUnit == Unit.GRAM) {
            return amount.multiply(gramsPerPiece);
        }
        if (unit == Unit.GRAM && packageUnit == Unit.PIECE) {
            return amount.divide(gramsPerPiece, 6, RoundingMode.HALF_UP);
        }
        return null;
    }
}
