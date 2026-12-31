package pl.mpospieszynski.mealplanner.catalog;

/** Sposób wyszukiwania przepisów, wybierany właściwością {@code mealplanner.search.mode}. */
public enum SearchMode {
    /** Podobne znaczenie: porównuje embeddingi. */
    VECTOR,
    /** Te same słowa, także odmienione. */
    FULL_TEXT,
    /** Oba sposoby naraz, połączone metodą RRF. */
    HYBRID
}
