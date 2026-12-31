package pl.mpospieszynski.mealplanner.account;

import java.time.OffsetDateTime;

/** {@code name} i {@code email} to {@code null}, gdy dostawca ich nie podał. */
record Account(
        long id, String name, String email, boolean emailVerified, AccountStatus status, OffsetDateTime createdAt) {
}
