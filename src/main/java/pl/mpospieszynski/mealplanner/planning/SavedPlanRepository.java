package pl.mpospieszynski.mealplanner.planning;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import pl.mpospieszynski.mealplanner.catalog.Store;

@Repository
class SavedPlanRepository {

    private final JdbcClient jdbcClient;

    SavedPlanRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    List<SavedPlan.Summary> findAll(long userId) {
        return jdbcClient.sql("""
                        select id, saved_at, plan ->> 'store' as store, plan ->> 'secondStore' as second_store,
                               jsonb_array_length(plan -> 'nutrition') as days,
                               jsonb_array_length(plan -> 'meals' -> 0 -> 'portions') as people,
                               array(select meal -> 'recipe' ->> 'title'
                                     from jsonb_array_elements(plan -> 'meals') with ordinality as planned (meal, place)
                                     order by place) as dishes
                        from saved_plan
                        where user_id = :userId
                        order by saved_at desc, id
                        """)
                .param("userId", userId)
                .query((row, rowNumber) -> new SavedPlan.Summary(
                        row.getObject("id", UUID.class),
                        savedAt(row),
                        row.getInt("days"),
                        row.getInt("people"),
                        Store.valueOf(row.getString("store")),
                        row.getString("second_store") == null ? null : Store.valueOf(row.getString("second_store")),
                        List.of((String[]) row.getArray("dishes").getArray())))
                .list();
    }

    Optional<SavedPlan> find(long userId, UUID id) {
        return jdbcClient.sql("select id, saved_at, plan from saved_plan where user_id = :userId and id = :id")
                .param("userId", userId)
                .param("id", id)
                .query((row, rowNumber) ->
                        new SavedPlan(row.getObject("id", UUID.class), savedAt(row), row.getString("plan")))
                .optional();
    }

    /**
     * Czy trwa zgoda na zapis alergenów. Blokada wiersza wstrzymuje jej wycofanie do końca transakcji, więc plan
     * zapisywany w tej samej chwili też straci ostrzeżenia.
     */
    boolean lockAllergenConsent(long userId) {
        return jdbcClient.sql("""
                        select allergen_consent_at is not null from user_preference where user_id = :userId for share
                        """)
                .param("userId", userId)
                .query(Boolean.class)
                .optional()
                .orElse(false);
    }

    /**
     * Zastąpienie planu nie zmienia daty. Zwraca {@code false}, gdy nowy plan nie mieści się w limicie. Zapisy naraz mogą
     * go przekroczyć o kilka, co nie szkodzi, bo limit chroni tylko miejsce w bazie.
     */
    boolean save(long userId, UUID id, String plan, int maxPlans) {
        return jdbcClient.sql("""
                        insert into saved_plan (user_id, id, plan)
                        select :userId, :id, cast(:plan as jsonb)
                        where (select count(*) from saved_plan where user_id = :userId and id <> :id) < :maxPlans
                        on conflict (user_id, id) do update set plan = excluded.plan
                        """)
                .param("userId", userId)
                .param("id", id)
                .param("plan", plan)
                .param("maxPlans", maxPlans)
                .update() == 1;
    }

    void delete(long userId, UUID id) {
        jdbcClient.sql("delete from saved_plan where user_id = :userId and id = :id")
                .param("userId", userId)
                .param("id", id)
                .update();
    }

    void removeWarnings(long userId) {
        jdbcClient.sql("""
                        update saved_plan
                        set plan = jsonb_set(plan, '{meals}', (
                            select jsonb_agg(jsonb_set(meal, '{warnings}', 'null') order by place)
                            from jsonb_array_elements(plan -> 'meals') with ordinality as planned (meal, place)))
                        where user_id = :userId
                        """)
                .param("userId", userId)
                .update();
    }

    private static Instant savedAt(ResultSet row) throws SQLException {
        return row.getObject("saved_at", OffsetDateTime.class).toInstant();
    }
}
