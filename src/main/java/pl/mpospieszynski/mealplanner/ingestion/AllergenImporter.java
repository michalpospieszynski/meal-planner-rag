package pl.mpospieszynski.mealplanner.ingestion;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.catalog.Allergen;
import pl.mpospieszynski.mealplanner.catalog.IngredientService;
import tools.jackson.databind.json.JsonMapper;

/**
 * Uzupełnia nieznane alergeny składników na podstawie pliku JSON sprawdzonego przez człowieka.
 * Pole {@code note} w pliku jest tylko dla sprawdzającego.
 */
@Component
class AllergenImporter {

    record Entry(@NotBlank String name, @NotNull Set<@NotNull Allergen> allergens) {
    }

    private final IngredientService ingredientService;
    private final JsonMapper jsonMapper;
    private final Validator validator;

    AllergenImporter(IngredientService ingredientService, JsonMapper jsonMapper, Validator validator) {
        this.ingredientService = ingredientService;
        this.jsonMapper = jsonMapper;
        this.validator = validator;
    }

    /** Jeden błąd odrzuca cały plik, bo pomyłka w alergenach może zaszkodzić. Zwraca liczbę uzupełnionych składników. */
    int importFile(Path file) {
        Map<String, Set<Allergen>> allergens = new HashMap<>();
        for (Entry entry : jsonMapper.readValue(file.toFile(), Entry[].class)) {
            Set<ConstraintViolation<Entry>> violations = validator.validate(entry);
            if (!violations.isEmpty()) {
                throw new ConstraintViolationException(entry.toString(), violations);
            }
            if (allergens.put(entry.name(), entry.allergens()) != null) {
                throw new IllegalArgumentException("Duplicate ingredient in " + file + ": " + entry.name());
            }
        }
        return ingredientService.fillUnknownAllergens(allergens);
    }
}
