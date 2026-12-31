package pl.mpospieszynski.mealplanner.planning;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Store;

/**
 * Wymiana jednego posiłku w gotowym planie. Planu nie zapisujemy, więc żądanie zawiera go w całości.
 * {@code request} to prośba, z której powstał, {@code store} to jego główny sklep, a {@code meals} to wszystkie posiłki.
 * {@code rejectedRecipeIds} to przepisy odrzucone wcześniej, żeby kolejna wymiana ich nie proponowała.
 */
record MealSwap(
        @NotNull @Valid NewPlan request,
        @NotNull Store store,
        @NotEmpty @Size(max = 21) List<@NotNull @Valid Meal> meals,
        @NotNull @Valid Place swap,
        @Size(max = 200) Set<@NotNull Long> rejectedRecipeIds) {

    MealSwap {
        rejectedRecipeIds = rejectedRecipeIds == null ? Set.of() : rejectedRecipeIds;
    }

    record Meal(@NotNull @Positive @Max(7) Integer day, @NotNull MealType type, @NotNull Long recipeId) {

        Place place() {
            return new Place(day, type);
        }
    }

    record Place(@NotNull @Positive @Max(7) Integer day, @NotNull MealType type) {
    }
}
