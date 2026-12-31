package pl.mpospieszynski.mealplanner.ingestion;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.catalog.NewNutrition;
import pl.mpospieszynski.mealplanner.catalog.NutritionService;
import tools.jackson.databind.json.JsonMapper;

/** Wczytuje wartości odżywcze składników z pliku JSON. Pole {@code sourceName} jest tylko dla człowieka. */
@Component
class NutritionImporter {

    record Report(int saved, List<NewNutrition> skipped) {
    }

    private final NutritionService nutritionService;
    private final JsonMapper jsonMapper;
    private final Validator validator;

    NutritionImporter(NutritionService nutritionService, JsonMapper jsonMapper, Validator validator) {
        this.nutritionService = nutritionService;
        this.jsonMapper = jsonMapper;
        this.validator = validator;
    }

    /** Zastępuje wszystkie wartości zawartością pliku. Jeden błąd odrzuca plik, a wartości się nie zmieniają. */
    Report importFile(Path file) {
        List<NewNutrition> nutrition = List.of(jsonMapper.readValue(file.toFile(), NewNutrition[].class));
        for (NewNutrition item : nutrition) {
            Set<ConstraintViolation<NewNutrition>> violations = validator.validate(item);
            if (!violations.isEmpty()) {
                throw new ConstraintViolationException(item.toString(), violations);
            }
        }
        List<NewNutrition> skipped = nutritionService.replaceAll(nutrition);
        return new Report(nutrition.size() - skipped.size(), skipped);
    }
}
