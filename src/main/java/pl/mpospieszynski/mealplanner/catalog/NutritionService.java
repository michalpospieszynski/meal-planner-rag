package pl.mpospieszynski.mealplanner.catalog;

import java.util.ArrayList;
import java.util.Collection;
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

    /** Zastępuje wszystkie wartości: albo wszystko, albo nic. Zwraca pominięte, bo nie ma ich składnika. */
    @Transactional
    public List<NewNutrition> replaceAll(List<NewNutrition> nutrition) {
        nutritionRepository.deleteAll();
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
