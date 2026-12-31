package pl.mpospieszynski.mealplanner.catalog;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/** Posiłki w kolejności, w jakiej jemy je w ciągu dnia. */
public enum MealType {
    /** Śniadanie. */
    BREAKFAST,
    /** Obiad. */
    LUNCH,
    /** Przekąska, planowana tylko na życzenie. */
    SNACK,
    /** Kolacja. */
    DINNER;

    /** Domyślny plan dnia. */
    public static final Set<MealType> MAIN_MEALS = Collections.unmodifiableSet(EnumSet.of(BREAKFAST, LUNCH, DINNER));
}
