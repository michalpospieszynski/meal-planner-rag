package pl.mpospieszynski.mealplanner.preferences;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import pl.mpospieszynski.mealplanner.catalog.Allergen;
import pl.mpospieszynski.mealplanner.catalog.Diet;
import pl.mpospieszynski.mealplanner.catalog.EnumArrays;
import pl.mpospieszynski.mealplanner.catalog.FoodGroup;

@Repository
class PreferencesRepository {

    private final JdbcClient jdbcClient;

    PreferencesRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    Optional<Preferences> find(long userId) {
        return jdbcClient.sql("""
                        select people, energy_kcal, diet, without_groups, without_ingredients, without_allergens,
                               allergen_consent_at is not null as allergen_consent
                        from user_preference
                        where user_id = :userId
                        """)
                .param("userId", userId)
                .query((row, rowNumber) -> new Preferences(
                        row.getObject("people", Integer.class),
                        Arrays.asList((Integer[]) row.getArray("energy_kcal").getArray()),
                        row.getString("diet") == null ? null : Diet.valueOf(row.getString("diet")),
                        EnumArrays.toSet(FoodGroup.class, row.getArray("without_groups")),
                        Set.of((String[]) row.getArray("without_ingredients").getArray()),
                        EnumArrays.toSet(Allergen.class, row.getArray("without_allergens")),
                        row.getBoolean("allergen_consent")))
                .optional();
    }

    /** Zastępuje wszystkie preferencje. Trwająca zgoda zachowuje pierwszą datę, a wycofana ją traci. */
    void save(long userId, Preferences preferences) {
        jdbcClient.sql("""
                        insert into user_preference as saved
                            (user_id, people, energy_kcal, diet, without_groups, without_ingredients, without_allergens,
                             allergen_consent_at)
                        values (:userId, :people, :energyKcal, :diet, :withoutGroups, :withoutIngredients, :withoutAllergens,
                                case when :consent then now() end)
                        on conflict (user_id) do update
                        set people = excluded.people,
                            energy_kcal = excluded.energy_kcal,
                            diet = excluded.diet,
                            without_groups = excluded.without_groups,
                            without_ingredients = excluded.without_ingredients,
                            without_allergens = excluded.without_allergens,
                            allergen_consent_at =
                                case when :consent then coalesce(saved.allergen_consent_at, now()) end
                        """)
                .param("userId", userId)
                .param("people", preferences.people())
                .param("energyKcal", preferences.energyKcal().toArray(Integer[]::new))
                .param("diet", preferences.diet() == null ? null : preferences.diet().name())
                .param("withoutGroups", EnumArrays.toNames(preferences.withoutGroups()))
                .param("withoutIngredients", preferences.withoutIngredients().toArray(String[]::new))
                .param("withoutAllergens", EnumArrays.toNames(preferences.withoutAllergens()))
                .param("consent", preferences.allergenConsent())
                .update();
    }
}
