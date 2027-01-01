package pl.mpospieszynski.mealplanner.ingestion;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.catalog.NewRecipe;
import pl.mpospieszynski.mealplanner.catalog.RecipeService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Wczytuje przepisy z pliku JSON: listy przepisów w formacie API z dodatkowym polem {@code key}. */
@Component
public class RecipeImporter {

    public record Report(int saved, int deleted, List<String> errors) {
    }

    private final RecipeService recipeService;
    private final JsonMapper jsonMapper;
    private final Validator validator;

    RecipeImporter(RecipeService recipeService, JsonMapper jsonMapper, Validator validator) {
        this.recipeService = recipeService;
        this.jsonMapper = jsonMapper;
        this.validator = validator;
    }

    /**
     * Pomija błędne przepisy i opisuje je w raporcie. Awaria bazy lub modelu przerywa import.
     * Zapisane już przepisy zostają, a ponowny import ich nie powieli.
     * Przepisy z importu, których nie ma już w pliku, usuwa, ale tylko gdy cały plik jest poprawny.
     */
    public Report importFile(Path file) {
        JsonNode recipes = jsonMapper.readTree(file.toFile());
        if (!recipes.isArray()) {
            throw new IllegalArgumentException(file + " must contain a JSON array of recipes");
        }
        int saved = 0;
        List<String> errors = new ArrayList<>();
        Set<String> usedKeys = new HashSet<>();
        for (int index = 0; index < recipes.size(); index++) {
            JsonNode node = recipes.get(index);
            String key = node.path("key").asString("").strip();
            try {
                NewRecipe recipe = parse(node, key);
                if (!usedKeys.add(key)) {
                    throw new InvalidRecipeException("duplicate key");
                }
                recipeService.saveShared(key, recipe);
                saved++;
            } catch (InvalidRecipeException exception) {
                errors.add("recipe " + (index + 1) + " (" + key + "): " + exception.getMessage());
            }
        }
        int deleted = errors.isEmpty() ? recipeService.deleteImportedExcept(usedKeys) : 0;
        return new Report(saved, deleted, errors);
    }

    private NewRecipe parse(JsonNode node, String key) {
        if (key.isEmpty()) {
            throw new InvalidRecipeException("missing key");
        }
        NewRecipe recipe;
        try {
            recipe = jsonMapper.treeToValue(node, NewRecipe.class);
        } catch (JacksonException exception) {
            throw new InvalidRecipeException(exception.getOriginalMessage());
        }
        Set<ConstraintViolation<NewRecipe>> violations = validator.validate(recipe);
        if (!violations.isEmpty()) {
            throw new InvalidRecipeException(violations.stream()
                    .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                    .sorted()
                    .collect(Collectors.joining(", ")));
        }
        return recipe;
    }

    private static class InvalidRecipeException extends RuntimeException {

        InvalidRecipeException(String message) {
            super(message);
        }
    }
}
