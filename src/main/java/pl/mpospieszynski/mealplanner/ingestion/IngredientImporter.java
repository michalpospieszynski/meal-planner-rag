package pl.mpospieszynski.mealplanner.ingestion;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.catalog.IngredientDetails;
import pl.mpospieszynski.mealplanner.catalog.IngredientService;
import tools.jackson.databind.json.JsonMapper;

/**
 * Dodaje brakujące składniki oraz uzupełnia nieznane alergeny i wagi sztuk na podstawie pliku JSON sprawdzonego przez człowieka.
 * Pole {@code note} w pliku jest tylko dla sprawdzającego.
 */
@Component
public class IngredientImporter {

    private final IngredientService ingredientService;
    private final JsonMapper jsonMapper;
    private final Validator validator;

    IngredientImporter(IngredientService ingredientService, JsonMapper jsonMapper, Validator validator) {
        this.ingredientService = ingredientService;
        this.jsonMapper = jsonMapper;
        this.validator = validator;
    }

    /** Jeden błąd odrzuca cały plik, bo pomyłka w alergenach może zaszkodzić. Zwraca liczbę składników z uzupełnionymi alergenami. */
    public int importFile(Path file) {
        List<IngredientDetails> ingredients =
                Arrays.asList(jsonMapper.readValue(file.toFile(), IngredientDetails[].class));
        Set<String> names = new HashSet<>();
        for (IngredientDetails ingredient : ingredients) {
            Set<ConstraintViolation<IngredientDetails>> violations = validator.validate(ingredient);
            if (!violations.isEmpty()) {
                throw new ConstraintViolationException(ingredient.toString(), violations);
            }
            if (!names.add(ingredient.name())) {
                throw new IllegalArgumentException("Duplicate ingredient in " + file + ": " + ingredient.name());
            }
        }
        return ingredientService.updateFromFile(ingredients);
    }
}
