package pl.mpospieszynski.mealplanner.catalog;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class IngredientRecognitionRepository {

    record Row(long ingredientId, IngredientRecognizer.Verdict verdict, Long suggestedId, String model) {
    }

    private final JdbcClient jdbcClient;

    IngredientRecognitionRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    Optional<Row> findById(long ingredientId) {
        return jdbcClient.sql("""
                        select ingredient_id, verdict, suggested_id, model
                        from ingredient_recognition
                        where ingredient_id = :ingredientId
                        """)
                .param("ingredientId", ingredientId)
                .query(Row.class)
                .optional();
    }

    /** Zwraca wyniki, które czekają na decyzję człowieka. */
    List<Row> findPending() {
        return jdbcClient.sql("""
                        select r.ingredient_id, r.verdict, r.suggested_id, r.model
                        from ingredient_recognition r
                        join ingredient i on i.id = r.ingredient_id
                        where r.verdict <> 'NEW'
                        order by i.name
                        """)
                .query(Row.class)
                .list();
    }

    /** Nie zastępuje wcześniejszego wyniku, bo mogła to być decyzja człowieka. */
    void insertIfAbsent(Row row) {
        jdbcClient.sql("""
                        insert into ingredient_recognition (ingredient_id, verdict, suggested_id, model)
                        values (:ingredientId, :verdict, :suggestedId, :model)
                        on conflict (ingredient_id) do nothing
                        """)
                .param("ingredientId", row.ingredientId())
                .param("verdict", row.verdict().name())
                .param("suggestedId", row.suggestedId())
                .param("model", row.model())
                .update();
    }

    void markAsSeparate(long ingredientId) {
        jdbcClient.sql("""
                        insert into ingredient_recognition (ingredient_id, verdict) values (:ingredientId, 'NEW')
                        on conflict (ingredient_id) do update set verdict = 'NEW', suggested_id = null, model = null
                        """)
                .param("ingredientId", ingredientId)
                .update();
    }
}
