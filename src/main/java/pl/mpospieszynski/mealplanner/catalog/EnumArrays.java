package pl.mpospieszynski.mealplanner.catalog;

import java.sql.Array;
import java.sql.SQLException;
import java.util.EnumSet;
import java.util.Set;

/** Zamienia zbiór wartości enum na kolumnę {@code text[]} i z powrotem. */
public final class EnumArrays {

    private EnumArrays() {
    }

    public static String[] toNames(Set<? extends Enum<?>> values) {
        return values.stream().map(Enum::name).toArray(String[]::new);
    }

    /** Zwraca {@code null}, gdy w bazie jest NULL. */
    public static <E extends Enum<E>> Set<E> toSet(Class<E> type, Array names) throws SQLException {
        if (names == null) {
            return null;
        }
        Set<E> values = EnumSet.noneOf(type);
        for (String name : (String[]) names.getArray()) {
            values.add(Enum.valueOf(type, name));
        }
        return values;
    }
}
