package pl.mpospieszynski.mealplanner.planning;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import pl.mpospieszynski.mealplanner.catalog.Store;

/** Plan z zakupami w jednym sklepie. */
record StorePlan(Store store, @JsonUnwrapped MealPlan plan) {
}
