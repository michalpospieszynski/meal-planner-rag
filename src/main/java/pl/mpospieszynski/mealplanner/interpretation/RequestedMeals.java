package pl.mpospieszynski.mealplanner.interpretation;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.text.PolishWords;

/**
 * Posiłki z prośby. Główne odczytuje model, a przekąskę i liczbę posiłków kod, więc prompt modelu ich nie zna.
 * {@code unclear} oznacza, że podana liczba posiłków nie zgadza się z odczytanymi i trzeba o nie zapytać.
 */
record RequestedMeals(Set<MealType> meals, boolean unclear) {

    private static final Map<String, Integer> NUMBERS = Map.ofEntries(
            Map.entry("jeden", 1), Map.entry("dwa", 2), Map.entry("dwoch", 2), Map.entry("dwoma", 2),
            Map.entry("trzy", 3), Map.entry("trzech", 3), Map.entry("trzema", 3),
            Map.entry("cztery", 4), Map.entry("czterech", 4), Map.entry("czterema", 4),
            Map.entry("piec", 5), Map.entry("pieciu", 5), Map.entry("piecioma", 5),
            Map.entry("szesc", 6), Map.entry("szesciu", 6));

    static RequestedMeals read(String text, List<MealType> readByModel) {
        List<String> words = PolishWords.split(text);
        Set<MealType> meals = EnumSet.copyOf(readByModel.isEmpty() ? MealType.MAIN_MEALS : readByModel);
        boolean snack = wantsSnack(words);
        Integer count = mealCount(words);
        if (snack) {
            meals.add(MealType.SNACK);
        }
        if (count == null) {
            return new RequestedMeals(meals, false);
        }
        if (count == MealType.values().length) {
            return new RequestedMeals(EnumSet.allOf(MealType.class), false);
        }
        // "3 posiłki i przekąska": przekąska nie zawsze jest wliczona w liczbę posiłków.
        return new RequestedMeals(meals, count != meals.size() && !(snack && count == meals.size() - 1));
    }

    private static boolean wantsSnack(List<String> words) {
        for (int i = 0; i < words.size(); i++) {
            String previous = i > 0 ? words.get(i - 1) : "";
            boolean secondBreakfast = words.get(i).startsWith("sniada") && (previous.startsWith("drugi") || previous.equals("ii"));
            boolean snack = words.get(i).startsWith("przekas") || words.get(i).startsWith("podwieczor") || secondBreakfast;
            int before = secondBreakfast ? i - 1 : i;
            boolean excluded = before > 0 && words.get(before - 1).equals("bez")
                    || before > 1 && words.get(before - 2).equals("nie");
            if (snack && !excluded) {
                return true;
            }
        }
        return false;
    }

    /** Liczba tuż przed słowem "posiłki", np. "4 posiłki" albo "trzema posiłkami". */
    private static Integer mealCount(List<String> words) {
        for (int i = 1; i < words.size(); i++) {
            if (words.get(i).startsWith("posil")) {
                String number = words.get(i - 1);
                if (number.matches("[1-9]")) {
                    return Integer.valueOf(number);
                }
                if (NUMBERS.containsKey(number)) {
                    return NUMBERS.get(number);
                }
            }
        }
        return null;
    }
}
