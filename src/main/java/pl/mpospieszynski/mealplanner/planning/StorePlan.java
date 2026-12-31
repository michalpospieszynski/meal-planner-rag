package pl.mpospieszynski.mealplanner.planning;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.util.List;
import pl.mpospieszynski.mealplanner.catalog.Store;

/** Plan z zakupami w jednym sklepie. Gdy to niemożliwe, {@code secondStore} to sklep z brakującymi produktami. */
record StorePlan(Store store, Store secondStore, @JsonUnwrapped MealPlan plan, List<DayNutrition> nutrition) {
}
