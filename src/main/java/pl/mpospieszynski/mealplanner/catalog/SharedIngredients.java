package pl.mpospieszynski.mealplanner.catalog;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Składniki, które łączą kilka przepisów. */
public final class SharedIngredients {

    private SharedIngredients() {
    }

    /** Uwzględnia tylko składniki z {@code considered}. Zwraca je alfabetycznie, a przepisy w podanej kolejności. */
    public static Map<String, List<Recipe>> find(Collection<Recipe> recipes, Set<String> considered) {
        Map<String, List<Recipe>> shared = new TreeMap<>();
        for (Recipe recipe : recipes) {
            recipe.ingredients().stream()
                    .map(RecipeIngredient::name)
                    .distinct()
                    .filter(considered::contains)
                    .forEach(name -> shared.computeIfAbsent(name, key -> new ArrayList<>()).add(recipe));
        }
        shared.values().removeIf(found -> found.size() < 2);
        return shared;
    }
}
