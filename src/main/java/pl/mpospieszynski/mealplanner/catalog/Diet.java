package pl.mpospieszynski.mealplanner.catalog;

import java.util.Set;

/** Dieta to nazwany zestaw wykluczonych grup. */
public enum Diet {
    VEGETARIAN(FoodGroup.MEAT, FoodGroup.FISH, FoodGroup.SEAFOOD),
    VEGAN(FoodGroup.values());

    private final Set<FoodGroup> excludedGroups;

    Diet(FoodGroup... excludedGroups) {
        this.excludedGroups = Set.of(excludedGroups);
    }

    public Set<FoodGroup> excludedGroups() {
        return excludedGroups;
    }
}
