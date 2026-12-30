package pl.mpospieszynski.mealplanner.ingestion;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.catalog.Allergen;
import pl.mpospieszynski.mealplanner.catalog.IngredientService;
import tools.jackson.databind.json.JsonMapper;

/**
 * Uzupełnia nieznane alergeny i wagi sztuk składników na podstawie pliku JSON sprawdzonego przez człowieka.
 * Pole {@code note} w pliku jest tylko dla sprawdzającego.
 */
@Component
class IngredientImporter {

    record Entry(
            @NotBlank String name,
            @NotNull Set<@NotNull Allergen> allergens,
            @Positive @Digits(integer = 5, fraction = 2) BigDecimal gramsPerPiece) {
    }

    private final IngredientService ingredientService;
    private final JsonMapper jsonMapper;
    private final Validator validator;

    IngredientImporter(IngredientService ingredientService, JsonMapper jsonMapper, Validator validator) {
        this.ingredientService = ingredientService;
        this.jsonMapper = jsonMapper;
        this.validator = validator;
    }

    /** Jeden błąd odrzuca cały plik, bo pomyłka w alergenach może zaszkodzić. Zwraca liczbę składników z uzupełnionymi alergenami. */
    int importFile(Path file) {
        Map<String, Set<Allergen>> allergens = new HashMap<>();
        Map<String, BigDecimal> gramsPerPiece = new HashMap<>();
        for (Entry entry : jsonMapper.readValue(file.toFile(), Entry[].class)) {
            Set<ConstraintViolation<Entry>> violations = validator.validate(entry);
            if (!violations.isEmpty()) {
                throw new ConstraintViolationException(entry.toString(), violations);
            }
            if (allergens.put(entry.name(), entry.allergens()) != null) {
                throw new IllegalArgumentException("Duplicate ingredient in " + file + ": " + entry.name());
            }
            if (entry.gramsPerPiece() != null) {
                gramsPerPiece.put(entry.name(), entry.gramsPerPiece());
            }
        }
        return ingredientService.updateFromFile(allergens, gramsPerPiece);
    }
}
