package pl.mpospieszynski.mealplanner.catalog;

import java.util.Locale;

/**
 * Witaminy i składniki mineralne pokazywane przy dniu planu. Nie wpływają na wybór dań.
 * {@code dailyIntake} to referencyjna wartość spożycia dla dorosłych (rozporządzenie UE 1169/2011, załącznik XIII).
 */
public enum Micronutrient {
    CALCIUM("mg", 800),
    IRON("mg", 14),
    MAGNESIUM("mg", 375),
    POTASSIUM("mg", 2000),
    VITAMIN_C("mg", 80),
    FOLATE("µg", 200),
    VITAMIN_B12("µg", 2.5),
    VITAMIN_D("µg", 5);

    private final String unit;
    private final double dailyIntake;

    Micronutrient(String unit, double dailyIntake) {
        this.unit = unit;
        this.dailyIntake = dailyIntake;
    }

    public String unit() {
        return unit;
    }

    public double dailyIntake() {
        return dailyIntake;
    }

    /** Kolumna w tabeli {@code ingredient_nutrition}. */
    String column() {
        return name().toLowerCase(Locale.ROOT);
    }
}
