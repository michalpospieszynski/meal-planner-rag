package pl.mpospieszynski.mealplanner.catalog;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IngredientService {

    /** Tyle składników naraz pyta się model, żeby jedna runda nie trwała zbyt długo. */
    private static final int ESTIMATED_AT_ONCE = 10;

    private final IngredientRepository ingredientRepository;
    private final NutritionRepository nutritionRepository;

    IngredientService(IngredientRepository ingredientRepository, NutritionRepository nutritionRepository) {
        this.ingredientRepository = ingredientRepository;
        this.nutritionRepository = nutritionRepository;
    }

    List<Ingredient> findAll() {
        return ingredientRepository.findAll();
    }

    /** Każda nazwa i odmiana wskazuje nazwę składnika. */
    public Map<String, String> findNamesByNameOrAlias() {
        Map<String, String> names = new HashMap<>();
        for (Ingredient ingredient : ingredientRepository.findAll()) {
            names.put(ingredient.name(), ingredient.name());
            ingredient.aliases().forEach(alias -> names.put(alias, ingredient.name()));
        }
        return names;
    }

    /** Nieznana nazwa to błąd: ciche pominięcie, np. po literówce, zmieniłoby wynik bez wiedzy użytkownika. */
    public Ingredient getByNameOrAlias(String name) {
        return ingredientRepository.findByNameOrAlias(IngredientRepository.normalizeName(name))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Unknown ingredient '" + name + "'"));
    }

    Ingredient updateAllergens(long id, Set<Allergen> allergens) {
        return ingredientRepository.updateAllergens(id, allergens).orElseThrow(() -> notFound(id));
    }

    Ingredient updatePossibleAllergens(long id, Set<Allergen> allergens) {
        return ingredientRepository.updatePossibleAllergens(id, allergens).orElseThrow(() -> notFound(id));
    }

    Ingredient updateFoodGroups(long id, Set<FoodGroup> foodGroups) {
        return ingredientRepository.updateFoodGroups(id, foodGroups).orElseThrow(() -> notFound(id));
    }

    /**
     * Dodaje brakujące składniki i uzupełnia istniejące: alergeny i grupy tylko nieznane, a wagę sztuki
     * i oznaczenie składnika podstawowego zawsze, jeśli są podane. Szacunki modelu zastępuje.
     * Zwraca liczbę składników z uzupełnionymi alergenami.
     */
    @Transactional
    public int updateFromFile(List<IngredientDetails> ingredients) {
        ingredientRepository.blockChanges();
        int updated = 0;
        for (IngredientDetails ingredient : ingredients) {
            String name = IngredientRepository.normalizeName(ingredient.name());
            ingredientRepository.insertIfUnknown(name);
            ingredientRepository.clearEstimate(name);
            if (ingredient.gramsPerPiece() != null) {
                ingredientRepository.updateGramsPerPiece(name, ingredient.gramsPerPiece());
            }
            if (ingredient.staple() != null) {
                ingredientRepository.updateStaple(name, ingredient.staple());
            }
            ingredientRepository.fillUnknownPossibleAllergens(name, ingredient.possibleAllergens());
            if (ingredient.foodGroups() != null) {
                ingredientRepository.fillUnknownFoodGroups(name, ingredient.foodGroups());
            }
            updated += ingredientRepository.fillUnknownAllergens(name, ingredient.allergens());
        }
        return updated;
    }

    public List<String> findNamesWithUnknownAllergens() {
        return ingredientRepository.findAll().stream()
                .filter(ingredient -> ingredient.allergens() == null)
                .map(Ingredient::name)
                .toList();
    }

    public List<String> findNamesToEstimate() {
        return ingredientRepository.findNamesToEstimate(ESTIMATED_AT_ONCE);
    }

    /** Nic nie zmienia, gdy w czasie pytania modelu ktoś uzupełnił składnik. */
    @Transactional
    public void saveEstimate(String name, IngredientEstimate estimate) {
        if (ingredientRepository.saveEstimate(name, estimate) && !nutritionRepository.exists(name)) {
            nutritionRepository.insert(estimate.nutrition());
        }
    }

    public void postponeEstimate(String name) {
        ingredientRepository.postponeEstimate(name);
    }

    /**
     * Dodaje odmianę nazwy. Jeśli odmiana jest już osobnym składnikiem, łączy go ze wskazanym.
     * Odmawia, gdy połączenie zgubiłoby informację o alergenach podaną przez człowieka. Gdy łączy model, odmawia też
     * przy innych alergenach lub grupach z szacunku, bo to druga, niezależna odpowiedź o tym samym składniku.
     * {@code model} to model, który podjął decyzję, albo {@code null}, gdy podjął ją człowiek.
     */
    @Transactional
    Ingredient addAlias(long id, String alias, String model) {
        String name = IngredientRepository.normalizeName(alias);
        ingredientRepository.blockChanges();
        Ingredient target = ingredientRepository.findById(id).orElseThrow(() -> notFound(id));
        if (name.equals(target.name()) || target.aliases().contains(name)) {
            return target;
        }

        Optional<Ingredient> existing = ingredientRepository.findByNameOrAlias(name);
        if (existing.isPresent()) {
            Ingredient duplicate = existing.get();
            if (!duplicate.name().equals(name)) {
                throw conflict("'" + name + "' is already an alias of '" + duplicate.name() + "'");
            }
            boolean checkEstimate = model != null;
            if (duplicate.allergens() != null && (duplicate.estimatedBy() == null || checkEstimate)
                    && !duplicate.allergens().equals(target.allergens())) {
                throw conflict("'" + name + "' and '" + target.name() + "' have different allergens");
            }
            if (checkEstimate && duplicate.foodGroups() != null && !duplicate.foodGroups().equals(target.foodGroups())) {
                throw conflict("'" + name + "' and '" + target.name() + "' have different food groups");
            }
            ingredientRepository.clearEstimate(name);
            ingredientRepository.merge(duplicate.id(), id);
        }
        ingredientRepository.insertAlias(name, id, model);
        return ingredientRepository.findById(id).orElseThrow();
    }

    private static ResponseStatusException notFound(long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Ingredient " + id + " not found");
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
