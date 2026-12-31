package pl.mpospieszynski.mealplanner.planning;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.List;
import pl.mpospieszynski.mealplanner.catalog.AllergenWarning;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Product;
import pl.mpospieszynski.mealplanner.catalog.Recipe;

/**
 * {@code buyElsewhere} to składniki spoza katalogu obu sklepów, już bez zapasów z domu. Nie znamy ich opakowań.
 * {@code leftovers} to nietrwałe resztki do zużycia, a {@code pantry} to produkty trwałe, które zostają w spiżarni.
 * Obie listy obejmują też niezużyte zapasy z prośby. {@code wastedPackages} to {@code leftovers} w opakowaniach, np. 0,75.
 * {@code cost} służy tylko do porównywania planów: to resztki, niedopasowanie do zapytania, odchylenie od celu dziennego i kary.
 */
public record MealPlan(
        List<Meal> meals,
        List<Purchase> shoppingList,
        List<StockItem> buyElsewhere,
        List<SharedProduct> sharedProducts,
        List<StockItem> leftovers,
        List<StockItem> pantry,
        double wastedPackages,
        @JsonIgnore double cost) {

    /**
     * Dni są liczone od 1. {@code portions} mówi, ile zwykłych porcji zjada każda osoba, a zakupy już to uwzględniają.
     * {@code warnings} mówią, że przepis może zawierać wykluczony alergen.
     */
    public record Meal(int day, MealType type, Recipe recipe, List<Double> portions, List<AllergenWarning> warnings) {
    }

    public record Purchase(Product product, int packages) {
    }

    /** Nietrwały produkt użyty w kilku daniach, w kolejności gotowania. */
    public record SharedProduct(String ingredient, List<String> recipes) {
    }
}
