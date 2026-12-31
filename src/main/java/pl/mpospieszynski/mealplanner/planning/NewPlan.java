package pl.mpospieszynski.mealplanner.planning;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.Set;
import pl.mpospieszynski.mealplanner.catalog.Allergen;
import pl.mpospieszynski.mealplanner.catalog.Diet;
import pl.mpospieszynski.mealplanner.catalog.FoodGroup;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.RecipeFilter;

/**
 * Prośba o plan. Pominięte {@code meals} oznaczają śniadanie, obiad i kolację, a pominięty filtr niczego nie ogranicza.
 * {@code pantry} to zapasy z domu, które plan zużywa przed zakupami.
 * {@code targets} to cele dzienne kolejnych osób, po jednym na osobę, a {@code null} to osoba bez celu, która je zwykłe
 * porcje. Bez żadnego celu wartości odżywcze nie wpływają na wybór.
 * {@code onlyOwnRecipes} układa plan tylko z przepisów użytkownika. Gdy jest ich za mało, planu nie ma.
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
        @Size(max = 200) List<@NotNull @Valid StockItem> pantry,
        List<@Valid NutritionTarget> targets,
        Boolean onlyOwnRecipes,
        @JsonAnySetter @Size(max = 0, message = "must be a supported field") Map<String, Object> unknownFields) {

    NewPlan {
        meals = meals == null ? MealType.MAIN_MEALS : meals;
        pantry = pantry == null ? List.of() : pantry;
        targets = targets == null ? List.of() : targets;
        onlyOwnRecipes = Boolean.TRUE.equals(onlyOwnRecipes);
    }

    @AssertTrue(message = "targets must have one entry per person")
    boolean isTargetForEveryPerson() {
        return targets.isEmpty() || people == null || targets.size() == people;
    }

    RecipeFilter filterFor(MealType meal) {
        return new RecipeFilter(withoutAllergens, withoutIngredients, maxTimeMinutes, meal, withoutGroups, diet, onlyOwnRecipes);
    }
}
