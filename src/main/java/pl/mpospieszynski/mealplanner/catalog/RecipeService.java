package pl.mpospieszynski.mealplanner.catalog;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class RecipeService {

    private static final int SEARCH_LIMIT = 10;

    private final RecipeRepository recipeRepository;
    private final EmbeddingModel embeddingModel;
    private final SearchMode searchMode;
    private final String embeddingModelName;
    private final boolean includeIngredients;
    private final String queryPrefix;

    RecipeService(
            RecipeRepository recipeRepository,
            EmbeddingModel embeddingModel,
            @Value("${mealplanner.search.mode}") SearchMode searchMode,
            @Value("${spring.ai.ollama.embedding.model}") String embeddingModelName,
            @Value("${mealplanner.embedding.include-ingredients}") boolean includeIngredients,
            @Value("${mealplanner.embedding.query-prefix}") String queryPrefix) {
        this.recipeRepository = recipeRepository;
        this.embeddingModel = embeddingModel;
        this.searchMode = searchMode;
        this.embeddingModelName = embeddingModelName;
        this.includeIngredients = includeIngredients;
        this.queryPrefix = queryPrefix;
    }

    Recipe add(NewRecipe newRecipe) {
        return save(null, newRecipe);
    }

    /**
     * Liczy embedding przed zapisem, więc gdy model nie działa, do bazy nic nie trafia.
     * Gdy przepis z takim kluczem już istnieje, zastępuje go w całości. Klucz {@code null} zawsze tworzy nowy.
     */
    public Recipe save(String importKey, NewRecipe newRecipe) {
        return recipeRepository.save(importKey, newRecipe, embed(textOf(newRecipe)));
    }

    /** Składniki mają tu nazwy z przepisu, a przy {@link #reindex} ze słownika, bo słownik poznajemy dopiero w bazie. */
    private RecipeText textOf(NewRecipe recipe) {
        if (!includeIngredients) {
            return RecipeText.of(recipe.title(), recipe.instructions());
        }
        List<String> names = recipe.ingredients().stream()
                .map(ingredient -> IngredientRepository.normalizeName(ingredient.name()))
                .toList();
        return RecipeText.withIngredients(recipe.title(), names, recipe.instructions());
    }

    /**
     * Przelicza embeddingi przepisów, w których zmienił się tekst lub model.
     * Każdy zapisuje osobno, więc po awarii ponowne uruchomienie dokończy resztę. Zwraca liczbę przeliczonych.
     */
    public int reindex() {
        Map<Long, String> savedHashes = recipeRepository.findTextHashes(embeddingModelName);
        int updated = 0;
        for (Map.Entry<Long, RecipeText> recipe : recipeRepository.findTexts(includeIngredients).entrySet()) {
            if (!recipe.getValue().hash().equals(savedHashes.get(recipe.getKey()))) {
                recipeRepository.saveEmbedding(recipe.getKey(), embed(recipe.getValue()));
                updated++;
            }
        }
        return updated;
    }

    private RecipeEmbedding embed(RecipeText text) {
        return new RecipeEmbedding(embeddingModelName, text.hash(), embeddingModel.embed(text.value()));
    }

    List<RecipeMatch> search(String query) {
        return search(query, SEARCH_LIMIT);
    }

    public List<RecipeMatch> search(String query, int limit) {
        return switch (searchMode) {
            case VECTOR ->
                    recipeRepository.findNearest(embeddingModel.embed(queryPrefix + query), embeddingModelName, limit);
            case FULL_TEXT -> recipeRepository.findByWords(FullTextQuery.of(query), limit);
        };
    }

    /** Klucze importu według id przepisu, {@code null} dla przepisów dodanych bez importu. */
    public Map<Long, String> findImportKeys() {
        return recipeRepository.findImportKeys();
    }

    Optional<Recipe> findById(long id) {
        return recipeRepository.findById(id);
    }
}
