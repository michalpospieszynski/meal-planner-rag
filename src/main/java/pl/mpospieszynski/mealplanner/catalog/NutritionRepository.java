package pl.mpospieszynski.mealplanner.catalog;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class NutritionRepository {

    private final JdbcClient jdbcClient;

    NutritionRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    void deleteAll() {
        jdbcClient.sql("delete from ingredient_nutrition").update();
    }

    /** Szuka składnika po nazwie lub odmianie. Zwraca {@code false}, gdy go nie ma. */
    boolean insert(NewNutrition nutrition) {
        return jdbcClient.sql("""
                        insert into ingredient_nutrition (ingredient_id, energy_kcal, protein, fat, carbohydrates, fibre,
                                                          grams_per_millilitre, source, source_id)
                        select id, :energyKcal, :protein, :fat, :carbohydrates, :fibre,
                               cast(:gramsPerMillilitre as numeric), :source, :sourceId
                        from ingredient
                        where name = :ingredient
                           or id = (select a.ingredient_id from ingredient_alias a where a.name = :ingredient)
                        """)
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
                               n.energy_kcal, n.protein, n.fat, n.carbohydrates, n.fibre
                        from ingredient_nutrition n
                        join ingredient i on i.id = n.ingredient_id
                        """)
                .query(row -> {
                    found.put(row.getString("name"), new IngredientNutrition(
                            new Nutrition(
                                    row.getDouble("energy_kcal"),
                                    row.getDouble("protein"),
                                    row.getDouble("fat"),
                                    row.getDouble("carbohydrates"),
                                    row.getDouble("fibre")),
                            row.getBigDecimal("grams_per_millilitre"),
                            row.getBigDecimal("grams_per_piece")));
                });
        return found;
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
