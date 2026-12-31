package pl.mpospieszynski.mealplanner.description;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import pl.mpospieszynski.mealplanner.catalog.MealType;

/** Plan do opisania. Zawiera tylko id przepisów: ich treść serwer bierze z bazy, a nie z żądania. */
record NewDescription(@NotEmpty @Size(max = 28) List<@NotNull @Valid Meal> meals) {

    record Meal(@NotNull @Positive @Max(7) Integer day, @NotNull MealType type, @NotNull Long recipeId) {
    }
}
