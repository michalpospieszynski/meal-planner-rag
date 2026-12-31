package pl.mpospieszynski.mealplanner.usage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Dzienne limity na użytkownika, żeby jedno konto nie zużyło budżetu na modele. Dzień zmienia się o północy w Polsce. */
@Service
public class UsageLimiter {

    private final JdbcClient jdbcClient;
    private final int aiRequests;
    private final int savedRecipes;

    UsageLimiter(
            JdbcClient jdbcClient,
            @Value("${mealplanner.daily-limits.ai-requests}") int aiRequests,
            @Value("${mealplanner.daily-limits.saved-recipes}") int savedRecipes) {
        this.jdbcClient = jdbcClient;
        this.aiRequests = aiRequests;
        this.savedRecipes = savedRecipes;
    }

    /**
     * Dolicza jedno użycie albo odrzuca żądanie z kodem 429. Wywołaj przed pracą, która kosztuje.
     * Sprawdza i dolicza jednym poleceniem, więc żądania wysłane naraz nie przekroczą limitu.
     */
    public void use(long userId, UsageKind kind) {
        int limit = switch (kind) {
            case AI_REQUEST -> aiRequests;
            case SAVED_RECIPE -> savedRecipes;
        };
        int counted = limit < 1 ? 0 : jdbcClient.sql("""
                        insert into daily_usage (user_id, kind, day, used)
                        values (:userId, :kind, (now() at time zone 'Europe/Warsaw')::date, 1)
                        on conflict (user_id, kind) do update
                        set day = excluded.day,
                            used = case when daily_usage.day = excluded.day then daily_usage.used + 1 else 1 end
                        where daily_usage.day <> excluded.day or daily_usage.used < :limit
                        """)
                .param("userId", userId)
                .param("kind", kind.name())
                .param("limit", limit)
                .update();
        if (counted == 0) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Daily limit reached");
        }
    }
}
