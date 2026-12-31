package pl.mpospieszynski.mealplanner.catalog;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class NutritionRepository {

    private static final String MICRONUTRIENTS =
            Arrays.stream(Micronutrient.values()).map(Micronutrient::column).collect(Collectors.joining(", "));

    /** Parametry nazywają się tak jak kolumny. */
    private static final String MICRONUTRIENT_PARAMS = Arrays.stream(Micronutrient.values())
            .map(micronutrient -> "cast(:" + micronutrient.column() + " as numeric)")
            .collect(Collectors.joining(", "));

    private final JdbcClient jdbcClient;

    NutritionRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** Zostawia szacunki modelu, bo dotyczą składników, których nie ma w pliku. */
    void deleteImported() {
        jdbcClient.sql("delete from ingredient_nutrition where source <> :model")
                .param("model", NewNutrition.MODEL)
                .update();
    }

    /** Szuka składnika po nazwie lub odmianie. */
    void deleteEstimate(String ingredient) {
        jdbcClient.sql("""
                        delete from ingredient_nutrition
                        where source = :model
                          and ingredient_id in (select id from ingredient where name = :ingredient
                                                union
                                                select ingredient_id from ingredient_alias where name = :ingredient)
                        """)
                .param("model", NewNutrition.MODEL)
                .param("ingredient", IngredientRepository.normalizeName(ingredient))
                .update();
    }

    boolean exists(String ingredient) {
        return jdbcClient.sql("""
                        select exists (select from ingredient_nutrition n
                                       join ingredient i on i.id = n.ingredient_id where i.name = :ingredient)
                        """)
                .param("ingredient", ingredient)
                .query(Boolean.class).single();
    }

    /** Szuka składnika po nazwie lub odmianie. Zwraca {@code false}, gdy go nie ma. */
    boolean insert(NewNutrition nutrition) {
        Map<String, Object> micronutrients = new HashMap<>();
        for (Micronutrient micronutrient : Micronutrient.values()) {
            micronutrients.put(micronutrient.column(), nutrition.micronutrients().get(micronutrient));
        }
        return jdbcClient.sql("""
                        insert into ingredient_nutrition (ingredient_id, energy_kcal, protein, fat, carbohydrates, fibre,
                                                          grams_per_millilitre, source, source_id, %s)
                        select id, :energyKcal, :protein, :fat, :carbohydrates, :fibre,
                               cast(:gramsPerMillilitre as numeric), :source, :sourceId, %s
                        from ingredient
                        where name = :ingredient
                           or id = (select a.ingredient_id from ingredient_alias a where a.name = :ingredient)
                        """.formatted(MICRONUTRIENTS, MICRONUTRIENT_PARAMS))
                .params(micronutrients)
                .param("ingredient", IngredientRepository.normalizeName(nutrition.ingredient()))
                .param("energyKcal", nutrition.energyKcal())
                .param("protein", nutrition.protein())
                .param("fat", nutrition.fat())
                .param("carbohydrates", nutrition.carbohydrates())
                .param("fibre", nutrition.fibre())
                .param("gramsPerMillilitre", nutrition.gramsPerMillilitre())
                .param("source", nutrition.source())
                .param("sourceId", nutrition.sourceId())
                .update() == 1;
    }

    /** Kluczem jest nazwa składnika. */
    Map<String, IngredientNutrition> findAll() {
        Map<String, IngredientNutrition> found = new HashMap<>();
        jdbcClient.sql("""
                        select i.name, i.grams_per_piece, n.grams_per_millilitre,
                               n.energy_kcal, n.protein, n.fat, n.carbohydrates, n.fibre, %s
                        from ingredient_nutrition n
                        join ingredient i on i.id = n.ingredient_id
                        """.formatted(MICRONUTRIENTS))
                .query(row -> {
                    found.put(row.getString("name"), new IngredientNutrition(
                            new Nutrition(
                                    row.getDouble("energy_kcal"),
                                    row.getDouble("protein"),
                                    row.getDouble("fat"),
                                    row.getDouble("carbohydrates"),
                                    row.getDouble("fibre")),
                            micronutrients(row),
                            row.getBigDecimal("grams_per_millilitre"),
                            row.getBigDecimal("grams_per_piece")));
                });
        return found;
    }

    private static Map<Micronutrient, Double> micronutrients(ResultSet row) throws SQLException {
        Map<Micronutrient, Double> known = new EnumMap<>(Micronutrient.class);
        for (Micronutrient micronutrient : Micronutrient.values()) {
            double value = row.getDouble(micronutrient.column());
            if (!row.wasNull()) {
                known.put(micronutrient, value);
            }
        }
        return known;
    }

    List<String> findIngredientsWithoutNutrition() {
        return jdbcClient.sql("""
                        select name from ingredient
                        where id not in (select ingredient_id from ingredient_nutrition)
                        order by name
                        """)
                .query(String.class).list();
    }
}
