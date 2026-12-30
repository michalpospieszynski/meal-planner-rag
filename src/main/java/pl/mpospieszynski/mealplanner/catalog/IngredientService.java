package pl.mpospieszynski.mealplanner.catalog;

import java.math.BigDecimal;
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

    private final IngredientRepository ingredientRepository;

    IngredientService(IngredientRepository ingredientRepository) {
        this.ingredientRepository = ingredientRepository;
    }

    List<Ingredient> findAll() {
        return ingredientRepository.findAll();
    }

    Ingredient updateAllergens(long id, Set<Allergen> allergens) {
        return ingredientRepository.updateAllergens(id, allergens).orElseThrow(() -> notFound(id));
    }

    /**
     * Uzupełnia istniejące składniki: alergeny tylko nieznane, a wagę sztuki zawsze, jeśli jest podana.
     * Zwraca liczbę składników z uzupełnionymi alergenami.
     */
    @Transactional
    public int updateFromFile(Map<String, Set<Allergen>> allergensByName, Map<String, BigDecimal> gramsPerPieceByName) {
        gramsPerPieceByName.forEach((name, gramsPerPiece) ->
                ingredientRepository.updateGramsPerPiece(IngredientRepository.normalizeName(name), gramsPerPiece));
        int updated = 0;
        for (Map.Entry<String, Set<Allergen>> entry : allergensByName.entrySet()) {
            String name = IngredientRepository.normalizeName(entry.getKey());
            updated += ingredientRepository.fillUnknownAllergens(name, entry.getValue());
        }
        return updated;
    }

    public List<String> findNamesWithUnknownAllergens() {
        return ingredientRepository.findAll().stream()
                .filter(ingredient -> ingredient.allergens() == null)
                .map(Ingredient::name)
                .toList();
    }

    /**
     * Dodaje odmianę nazwy. Jeśli odmiana jest już osobnym składnikiem, łączy go ze wskazanym.
     * Odmawia, gdy połączenie zgubiłoby informację o alergenach.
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
            if (duplicate.allergens() != null && !duplicate.allergens().equals(target.allergens())) {
                throw conflict("'" + name + "' and '" + target.name() + "' have different allergens");
            }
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
