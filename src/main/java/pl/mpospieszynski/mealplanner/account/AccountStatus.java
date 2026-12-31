package pl.mpospieszynski.mealplanner.account;

public enum AccountStatus {
    /** Czeka na decyzję administratora. */
    PENDING,
    /** Może korzystać z aplikacji. */
    APPROVED,
    /** Administrator odmówił dostępu albo go odebrał. */
    REJECTED
}
