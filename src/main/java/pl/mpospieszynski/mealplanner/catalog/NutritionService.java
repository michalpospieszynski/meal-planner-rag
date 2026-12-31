package pl.mpospieszynski.mealplanner.catalog;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NutritionService {

    private final NutritionRepository nutritionRepository;

    NutritionService(NutritionRepository nutritionRepository) {
        this.nutritionRepository = nutritionRepository;
    }

    /** Zastępuje wszystkie wartości oprócz szacunków modelu dla pozostałych składników: albo wszystko, albo nic. Zwraca pominięte, bo nie ma ich składnika. */
    @Transactional
    public List<NewNutrition> replaceAll(List<NewNutrition> nutrition) {
        nutritionRepository.deleteImported();
        nutrition.forEach(item -> nutritionRepository.deleteEstimate(item.ingredient()));
        return nutrition.stream().filter(item -> !nutritionRepository.insert(item)).toList();
    }

    public List<String> findIngredientsWithoutNutrition() {
        return nutritionRepository.findIngredientsWithoutNutrition();
    }

    /** Kluczem jest id przepisu. Wartości nie są zaokrąglone. */
    public Map<Long, RecipeNutrition> calculate(Collection<Recipe> recipes) {
        Map<String, IngredientNutrition> known = nutritionRepository.findAll();
        Map<Long, RecipeNutrition> calculated = new HashMap<>();
        recipes.forEach(recipe -> calculated.put(recipe.id(), calculate(recipe, known)));
        return calculated;
    }

    /** Wartości jednej porcji, bez zaokrąglenia. Kluczem jest id przepisu. */
    public Map<Long, Map<Micronutrient, MicronutrientAmount>> calculateMicronutrients(Collection<Recipe> recipes) {
        Map<String, IngredientNutrition> known = nutritionRepository.findAll();
        Map<Long, Map<Micronutrient, MicronutrientAmount>> calculated = new HashMap<>();
        for (Recipe recipe : recipes) {
            Map<Micronutrient, MicronutrientAmount> amounts = new EnumMap<>(Micronutrient.class);
            for (Micronutrient micronutrient : Micronutrient.values()) {
                amounts.put(micronutrient, calculate(micronutrient, recipe, known));
            }
            calculated.put(recipe.id(), amounts);
        }
        return calculated;
    }

    /** Inaczej niż przy energii brak wartości nie ukrywa sumy, bo te dane mają luki i są tylko informacją. */
    private static MicronutrientAmount calculate(
            Micronutrient micronutrient, Recipe recipe, Map<String, IngredientNutrition> known) {
        double total = 0;
        List<String> missing = new ArrayList<>();
        for (RecipeIngredient ingredient : recipe.ingredients()) {
            IngredientNutrition nutrition = known.get(ingredient.name());
            Double part = nutrition == null
                    ? null
                    : nutrition.of(micronutrient, ingredient.amount(), ingredient.unit());
            if (part == null) {
                missing.add(ingredient.name());
            } else {
                total += part;
            }
        }
        return new MicronutrientAmount(total / recipe.servings(), missing);
    }

    private static RecipeNutrition calculate(Recipe recipe, Map<String, IngredientNutrition> known) {
        Nutrition total = Nutrition.ZERO;
        List<String> missing = new ArrayList<>();
        for (RecipeIngredient ingredient : recipe.ingredients()) {
            IngredientNutrition nutrition = known.get(ingredient.name());
            Nutrition part = nutrition == null ? null : nutrition.of(ingredient.amount(), ingredient.unit());
            if (part == null) {
                missing.add(ingredient.name());
            } else {
                total = total.plus(part);
            }
        }
        return new RecipeNutrition(missing.isEmpty() ? total.times(1.0 / recipe.servings()) : null, missing);
    }
}
