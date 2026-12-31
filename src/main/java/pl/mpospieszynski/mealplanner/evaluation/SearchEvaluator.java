package pl.mpospieszynski.mealplanner.evaluation;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.catalog.RecipeFilter;
import pl.mpospieszynski.mealplanner.catalog.RecipeMatch;
import pl.mpospieszynski.mealplanner.catalog.RecipeService;
import pl.mpospieszynski.mealplanner.ingestion.IngredientImporter;
import pl.mpospieszynski.mealplanner.ingestion.RecipeImporter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Wczytuje przepisy i zapytania testowe, a potem mierzy zwykłe wyszukiwanie aplikacji. */
@Component
class SearchEvaluator {

    /** Tyle wyników potrzebuje najszersza miara, Recall@20. */
    static final int LIMIT = 20;

    record Result(EvaluationQuery query, List<String> found, double topScore, double millis) {
    }

    private final RecipeImporter recipeImporter;
    private final IngredientImporter ingredientImporter;
    private final RecipeService recipeService;
    private final JsonMapper jsonMapper;

    SearchEvaluator(
            RecipeImporter recipeImporter,
            IngredientImporter ingredientImporter,
            RecipeService recipeService,
            JsonMapper jsonMapper) {
        this.recipeImporter = recipeImporter;
        this.ingredientImporter = ingredientImporter;
        this.recipeService = recipeService;
        this.jsonMapper = jsonMapper;
    }

    List<Result> evaluate(Path recipesFile, Path ingredientsFile, Path queriesFile) {
        List<EvaluationQuery> queries = Arrays.asList(
                jsonMapper.readValue(queriesFile.toFile(), EvaluationQuery[].class));
        Set<String> expectedKeys = readKeys(recipesFile);
        for (EvaluationQuery query : queries) {
            if (!expectedKeys.containsAll(query.grades().keySet())) {
                throw new IllegalArgumentException("Query " + query.id() + " grades an unknown recipe");
            }
        }

        List<String> errors = recipeImporter.importFile(recipesFile).errors();
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException("Invalid recipes: " + String.join("; ", errors));
        }
        ingredientImporter.importFile(ingredientsFile);
        Map<Long, String> keys = recipeService.findImportKeys();
        if (!expectedKeys.equals(new HashSet<>(keys.values()))) {
            throw new IllegalStateException("The database contains recipes that are not in " + recipesFile);
        }

        recipeService.search(null, queries.getFirst().query(), RecipeFilter.NONE, LIMIT); // rozgrzewka, żeby nie zawyżyć czasu pierwszego
        return queries.stream().map(query -> measure(query, keys)).toList();
    }

    private Result measure(EvaluationQuery query, Map<Long, String> keys) {
        long start = System.nanoTime();
        List<RecipeMatch> matches = recipeService.search(null, query.query(), query.filter(), LIMIT);
        double millis = (System.nanoTime() - start) / 1e6;
        return new Result(
                query,
                matches.stream().map(match -> keys.get(match.recipe().id())).toList(),
                matches.isEmpty() ? 0 : matches.getFirst().score(),
                millis);
    }

    private Set<String> readKeys(Path recipesFile) {
        Set<String> keys = new HashSet<>();
        for (JsonNode recipe : jsonMapper.readTree(recipesFile.toFile())) {
            keys.add(recipe.path("key").asString("").strip());
        }
        return keys;
    }
}
