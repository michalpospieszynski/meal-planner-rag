package pl.mpospieszynski.mealplanner.usage;

/** Co liczymy użytkownikowi, bo kosztuje. */
public enum UsageKind {
    /** Odczyt przepisu, odczyt prośby o plan albo opis planu. */
    AI_REQUEST,
    /** Nowe nazwy składników z przepisu sprawdzają potem w tle płatne modele. */
    SAVED_RECIPE
}
