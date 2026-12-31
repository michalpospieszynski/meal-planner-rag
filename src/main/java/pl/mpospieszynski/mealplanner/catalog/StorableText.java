package pl.mpospieszynski.mealplanner.catalog;

/** Usuwa z tekstu znaki, których PostgreSQL nie zapisze albo których nie widać. Trafiają się w tekście z PDF-ów. */
final class StorableText {

    private StorableText() {
    }

    /** Zostawia nowe wiersze i tabulatory. Połówka znaku spoza podstawowego zestawu, np. uciętego emoji, też znika. */
    static String clean(String text) {
        if (text == null) {
            return null;
        }
        StringBuilder clean = new StringBuilder(text.length());
        text.codePoints()
                .filter(character -> character == '\n' || character == '\r' || character == '\t' || !Character.isISOControl(character))
                .filter(character -> Character.getType(character) != Character.SURROGATE)
                .forEach(clean::appendCodePoint);
        return clean.toString();
    }
}
