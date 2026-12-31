package pl.mpospieszynski.mealplanner.catalog;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RecipeService {

    private static final int SEARCH_LIMIT = 10;

    /** Co najmniej tyle wyników trafia do RRF i rerankera, żeby krótki wynik nie zależał od ucięcia list. */
    private static final int CANDIDATES = 20;

    private final RecipeRepository recipeRepository;
    private final IngredientRepository ingredientRepository;
    private final EmbeddingModel embeddingModel;
    private final Optional<RecipeReranker> reranker;
    private final SearchMode searchMode;
    private final String embeddingModelName;
    private final boolean includeIngredients;
    private final String queryPrefix;

    RecipeService(
            RecipeRepository recipeRepository,
            IngredientRepository ingredientRepository,
            EmbeddingModel embeddingModel,
            Optional<RecipeReranker> reranker,
            @Value("${mealplanner.search.mode}") SearchMode searchMode,
            @Value("${spring.ai.ollama.embedding.model}") String embeddingModelName,
            @Value("${mealplanner.embedding.include-ingredients}") boolean includeIngredients,
            @Value("${mealplanner.embedding.query-prefix}") String queryPrefix) {
        this.recipeRepository = recipeRepository;
        this.ingredientRepository = ingredientRepository;
        this.embeddingModel = embeddingModel;
        this.reranker = reranker;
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

    List<RecipeMatch> search(String query, RecipeFilter filter) {
        return search(query, filter, SEARCH_LIMIT);
    }

    /**
     * Zwraca tylko przepisy spełniające filtr. Te, które mogą zawierać wykluczony alergen, są po pewnych
     * i mają ostrzeżenie, więc trafiają do wyniku dopiero, gdy pewnych jest mniej niż {@code limit}.
     */
    public List<RecipeMatch> search(String query, RecipeFilter filter, int limit) {
        Long[] withoutIngredients = filter.withoutIngredients().stream()
                .map(this::findIngredientId)
                .toArray(Long[]::new);
        if (reranker.isEmpty()) {
            return find(query, filter, withoutIngredients, limit);
        }
        List<RecipeMatch> candidates = find(query, filter, withoutIngredients, Math.max(limit, CANDIDATES));
        return reranker.get().rerank(query, candidates).stream().limit(limit).toList();
    }

    private List<RecipeMatch> find(String query, RecipeFilter filter, Long[] withoutIngredients, int limit) {
        return switch (searchMode) {
            case VECTOR -> findNearest(query, filter, withoutIngredients, limit);
            case FULL_TEXT -> findByWords(query, filter, withoutIngredients, limit);
            case HYBRID -> {
                int candidates = Math.max(limit, CANDIDATES);
                yield RankFusion.fuse(
                        List.of(findNearest(query, filter, withoutIngredients, candidates),
                                findByWords(query, filter, withoutIngredients, candidates)),
                        limit);
            }
        };
    }

    private List<RecipeMatch> findNearest(String query, RecipeFilter filter, Long[] withoutIngredients, int limit) {
        return recipeRepository.findNearest(
                embeddingModel.embed(queryPrefix + query), embeddingModelName, filter, withoutIngredients, limit);
    }

    private List<RecipeMatch> findByWords(String query, RecipeFilter filter, Long[] withoutIngredients, int limit) {
        return recipeRepository.findByWords(FullTextQuery.of(query), filter, withoutIngredients, limit);
    }

    /** Nieznana nazwa to błąd: ciche pominięcie wykluczenia, np. po literówce, zwróciłoby niechciane przepisy. */
    private long findIngredientId(String name) {
        return ingredientRepository.findByNameOrAlias(IngredientRepository.normalizeName(name))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Unknown ingredient '" + name + "'"))
                .id();
    }

    /** Klucze importu według id przepisu, {@code null} dla przepisów dodanych bez importu. */
    public Map<Long, String> findImportKeys() {
        return recipeRepository.findImportKeys();
    }

    Optional<Recipe> findById(long id) {
        return recipeRepository.findById(id);
    }
}
