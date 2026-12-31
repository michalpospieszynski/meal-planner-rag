package pl.mpospieszynski.mealplanner.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.EnumSet;
import java.util.Set;

/**
 * Twarde warunki wyszukiwania, sprawdzane w SQL. Pominięty warunek niczego nie ogranicza.
 * {@code onlyOwnRecipes} zostawia tylko przepisy, które dodał użytkownik.
 */
public record RecipeFilter(
        Set<@NotNull Allergen> withoutAllergens,
        Set<@NotBlank String> withoutIngredients,
        @Positive Integer maxTimeMinutes,
        MealType mealType,
        Set<@NotNull FoodGroup> withoutGroups,
        Diet diet,
        Boolean onlyOwnRecipes) {

    public static final RecipeFilter NONE = new RecipeFilter(null, null, null, null, null, null, false);

    public RecipeFilter {
        withoutAllergens = withoutAllergens == null ? Set.of() : withoutAllergens;
        withoutIngredients = withoutIngredients == null ? Set.of() : withoutIngredients;
        withoutGroups = withoutGroups == null ? Set.of() : withoutGroups;
        onlyOwnRecipes = Boolean.TRUE.equals(onlyOwnRecipes);
    }

    /** Grupy wykluczone wprost oraz przez dietę. */
    Set<FoodGroup> allExcludedGroups() {
        Set<FoodGroup> groups = EnumSet.noneOf(FoodGroup.class);
        groups.addAll(withoutGroups);
        if (diet != null) {
            groups.addAll(diet.excludedGroups());
        }
        return groups;
    }
}
