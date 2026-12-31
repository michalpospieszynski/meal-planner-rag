package pl.mpospieszynski.mealplanner.planning;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import pl.mpospieszynski.mealplanner.catalog.Allergen;
import pl.mpospieszynski.mealplanner.catalog.Diet;
import pl.mpospieszynski.mealplanner.catalog.FoodGroup;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.RecipeFilter;

/**
 * Prośba o plan. Pominięte {@code meals} oznaczają wszystkie posiłki, a pominięty filtr niczego nie ogranicza.
 * {@code unknownFields} zbiera nieznane pola, żeby literówka w nazwie filtra była błędem, a nie cichym pominięciem.
 */
record NewPlan(
        @NotBlank String query,
        @NotNull @Positive @Max(7) Integer days,
        @NotNull @Positive @Max(20) Integer people,
        @NotEmpty Set<@NotNull MealType> meals,
        Set<@NotNull Allergen> withoutAllergens,
        Set<@NotBlank String> withoutIngredients,
        @Positive Integer maxTimeMinutes,
        Set<@NotNull FoodGroup> withoutGroups,
        Diet diet,
        @JsonAnySetter @Size(max = 0, message = "must be a supported field") Map<String, Object> unknownFields) {

    NewPlan {
        meals = meals == null ? EnumSet.allOf(MealType.class) : meals;
    }

    RecipeFilter filterFor(MealType meal) {
        return new RecipeFilter(withoutAllergens, withoutIngredients, maxTimeMinutes, meal, withoutGroups, diet);
    }
}
