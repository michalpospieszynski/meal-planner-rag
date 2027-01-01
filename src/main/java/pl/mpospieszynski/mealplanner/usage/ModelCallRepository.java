package pl.mpospieszynski.mealplanner.usage;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.language.ModelTask;

@Repository
class ModelCallRepository {

    /** Dłużej nie trzymamy, a ekran pokazuje najwyżej 30 dni. */
    private static final int KEPT_DAYS = 90;

    /** Początek pierwszego z ostatnich dni. Dzień zmienia się o północy w Polsce, tak jak przy dziennych limitach. */
    private static final String SINCE = """
            where called_at >= ((now() at time zone 'Europe/Warsaw')::date - (:days - 1))::timestamp at time zone 'Europe/Warsaw'
            """;

    private final JdbcClient jdbcClient;

    ModelCallRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** Typowy czas to mediana udanych wywołań. {@code unpriced} to wywołania, których kosztu nie znamy. */
    record TaskUsage(
            ModelTask task, String model, int calls, int failures, BigDecimal costUsd, int unpriced,
            Long typicalMillis, long longestMillis) {
    }

    record FailureCount(ModelTask task, ModelFailure failure, int calls, Instant lastAt) {
    }

    /** Osobna transakcja: wywołanie kosztowało także wtedy, gdy praca, która go potrzebowała, zostanie wycofana. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void save(ModelTask task, String model, long millis, int inputTokens, int outputTokens, BigDecimal costUsd,
            ModelFailure failure) {
        jdbcClient.sql("delete from model_call where called_at < now() - make_interval(days => :days)")
                .param("days", KEPT_DAYS)
                .update();
        jdbcClient.sql("""
                        insert into model_call (task, model, duration_ms, input_tokens, output_tokens, cost_usd, failure)
                        values (:task, :model, :millis, :input, :output, :cost, :failure)
                        """)
                .param("task", task.name())
                .param("model", model)
                .param("millis", millis)
                .param("input", inputTokens)
                .param("output", outputTokens)
                .param("cost", costUsd)
                .param("failure", failure == null ? null : failure.name())
                .update();
    }

    List<TaskUsage> findUsage(int days) {
        return jdbcClient.sql("""
                        select task, model, count(*) as calls, count(failure) as failures,
                               coalesce(sum(cost_usd), 0) as cost_usd, count(*) - count(cost_usd) as unpriced,
                               round(percentile_cont(0.5) within group (order by duration_ms)
                                     filter (where failure is null))::bigint as typical_millis,
                               max(duration_ms) as longest_millis
                        from model_call
                        """ + SINCE + "group by task, model order by cost_usd desc, calls desc, task, model")
                .param("days", days)
                .query(TaskUsage.class)
                .list();
    }

    List<FailureCount> findFailures(int days) {
        return jdbcClient.sql("select task, failure, count(*) as calls, max(called_at) as last_at from model_call "
                        + SINCE + "and failure is not null group by task, failure order by last_at desc")
                .param("days", days)
                .query(FailureCount.class)
                .list();
    }
}
