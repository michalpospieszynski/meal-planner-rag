package pl.mpospieszynski.mealplanner.account;

/** Dane do pokazania zalogowanej osobie. {@code name} i {@code email} to {@code null}, gdy dostawca ich nie podał. */
record Account(String name, String email, AccountStatus status) {
}
