package pl.mpospieszynski.mealplanner.preferences;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import pl.mpospieszynski.mealplanner.catalog.Allergen;
import pl.mpospieszynski.mealplanner.catalog.Diet;
import pl.mpospieszynski.mealplanner.catalog.FoodGroup;

/**
 * Stałe ustalenia użytkownika, dodawane do każdej prośby o plan. {@code people} i {@code diet} mogą być {@code null}.
 * {@code energyKcal} to cele na dzień kolejnych osób: {@code null} to osoba bez celu, a pusta lista: nikt go nie ma.
 * Zbiory są wymagane, także puste, żeby literówka w nazwie pola nie usunęła po cichu wykluczeń.
 */
public record Preferences(
        @Positive @Max(20) Integer people,
        List<@Min(1000) @Max(5000) Integer> energyKcal,
        Diet diet,
        @NotNull Set<@NotNull FoodGroup> withoutGroups,
        @NotNull @Size(max = 100) Set<@NotBlank String> withoutIngredients,
        @NotNull Set<@NotNull Allergen> withoutAllergens,
        @NotNull Boolean allergenConsent) {

    public static final Preferences NONE = new Preferences(null, List.of(), null, Set.of(), Set.of(), Set.of(), false);

    public Preferences {
        energyKcal = energyKcal == null || energyKcal.stream().allMatch(Objects::isNull) ? List.of() : energyKcal;
    }

    @JsonIgnore
    @AssertTrue(message = "energyKcal must have one entry per person")
    public boolean isEnergyGivenForEachPerson() {
        return energyKcal.isEmpty() || people != null && energyKcal.size() == people;
    }

    /** Alergeny mogą być danymi o zdrowiu, więc bez osobnej zgody ich nie zapisujemy. Pilnuje tego też baza. */
    @JsonIgnore
    @AssertTrue(message = "saving allergens requires consent")
    public boolean isConsentGivenForAllergens() {
        return withoutAllergens == null || withoutAllergens.isEmpty() || Boolean.TRUE.equals(allergenConsent);
    }
}
