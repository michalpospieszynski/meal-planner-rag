package pl.mpospieszynski.mealplanner.catalog;

/** Energia w kilokaloriach, reszta w gramach. {@code carbohydrates} nie obejmuje błonnika. */
public record Nutrition(double energyKcal, double protein, double fat, double carbohydrates, double fibre) {

    public static final Nutrition ZERO = new Nutrition(0, 0, 0, 0, 0);

    public Nutrition plus(Nutrition other) {
        return new Nutrition(
                energyKcal + other.energyKcal,
                protein + other.protein,
                fat + other.fat,
                carbohydrates + other.carbohydrates,
                fibre + other.fibre);
    }

    public Nutrition times(double factor) {
        return new Nutrition(
                energyKcal * factor, protein * factor, fat * factor, carbohydrates * factor, fibre * factor);
    }

    /** Do pokazania: pełne kilokalorie i dziesiąte części grama. Sumuj wartości przed zaokrągleniem. */
    public Nutrition rounded() {
        return new Nutrition(
                Math.round(energyKcal), tenths(protein), tenths(fat), tenths(carbohydrates), tenths(fibre));
    }

    private static double tenths(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
