package pl.mpospieszynski.mealplanner.planning;

import com.fasterxml.jackson.annotation.JsonRawValue;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import pl.mpospieszynski.mealplanner.catalog.Store;

/** {@code plan} to JSON z bazy, taki jak przy zapisie, więc późniejsza zmiana klas planu nie zablokuje odczytu starego. */
record SavedPlan(UUID id, Instant savedAt, @JsonRawValue String plan) {

    /** Pozycja na liście. {@code dishes} to nazwy dań w kolejności z planu. */
    record Summary(
            UUID id, Instant savedAt, int days, int people, Store store, Store secondStore, List<String> dishes) {
    }
}
