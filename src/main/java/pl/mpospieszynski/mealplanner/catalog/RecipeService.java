package pl.mpospieszynski.mealplanner.catalog;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import pl.mpospieszynski.mealplanner.usage.UsageKind;
import pl.mpospieszynski.mealplanner.usage.UsageLimiter;

@Service
public class RecipeService {

    private static final int SEARCH_LIMIT = 10;

    /** Co najmniej tyle wyników trafia do RRF i rerankera, żeby krótki wynik nie zależał od ucięcia list. */
    private static final int CANDIDATES = 20;

    private final RecipeRepository recipeRepository;
    private final IngredientService ingredientService;
    private final UsageLimiter usageLimiter;
    private final EmbeddingModel embeddingModel;
    private final Optional<RecipeReranker> reranker;
    private final SearchMode searchMode;
    private final String embeddingModelName;
    private final boolean includeIngredients;
    private final String queryPrefix;

    RecipeService(
            RecipeRepository recipeRepository,
            IngredientService ingredientService,
            UsageLimiter usageLimiter,
            EmbeddingModel embeddingModel,
            Optional<RecipeReranker> reranker,
            @Value("${mealplanner.search.mode}") SearchMode searchMode,
            @Value("${spring.ai.ollama.embedding.model}") String embeddingModelName,
            @Value("${mealplanner.embedding.include-ingredients}") boolean includeIngredients,
            @Value("${mealplanner.embedding.query-prefix}") String queryPrefix) {
        this.recipeRepository = recipeRepository;
        this.ingredientService = ingredientService;
        this.usageLimiter = usageLimiter;
        this.embeddingModel = embeddingModel;
        this.reranker = reranker;
        this.searchMode = searchMode;
        this.embeddingModelName = embeddingModelName;
        this.includeIngredients = includeIngredients;
        this.queryPrefix = queryPrefix;
    }

    /** Liczy embedding przed zapisem, więc gdy model nie działa, do bazy nic nie trafia i limit się nie zmniejsza. */
    Recipe addOwn(long userId, NewRecipe newRecipe) {
        RecipeEmbedding embedding = embed(textOf(newRecipe));
        usageLimiter.use(userId, UsageKind.SAVED_RECIPE);
        return recipeRepository.save(null, userId, newRecipe, embedding);
    }

    /**
     * Zapisuje przepis wspólny, widoczny dla wszystkich. Embedding liczy przed zapisem.
     * Gdy przepis z takim kluczem już istnieje, zastępuje go w całości. Klucz {@code null} zawsze tworzy nowy.
     */
    public Recipe saveShared(String importKey, NewRecipe newRecipe) {
        return recipeRepository.save(importKey, null, newRecipe, embed(textOf(newRecipe)));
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

    List<RecipeMatch> search(Long userId, String query, RecipeFilter filter) {
        return search(userId, query, filter, SEARCH_LIMIT);
    }

    /**
     * Zwraca tylko przepisy spełniające filtr: wspólne i własne użytkownika, a dla {@code null} same wspólne.
     * {@code userId} nie należy do filtra, bo filtr powstaje z parametrów żądania.
     * Te, które mogą zawierać wykluczony alergen, są po pewnych
     * i mają ostrzeżenie, więc trafiają do wyniku dopiero, gdy pewnych jest mniej niż {@code limit}.
     */
    public List<RecipeMatch> search(Long userId, String query, RecipeFilter filter, int limit) {
        Long[] withoutIngredients = filter.withoutIngredients().stream()
                .map(name -> ingredientService.getByNameOrAlias(name).id())
                .toArray(Long[]::new);
        if (reranker.isEmpty()) {
            return find(userId, query, filter, withoutIngredients, limit);
        }
        List<RecipeMatch> candidates = find(userId, query, filter, withoutIngredients, Math.max(limit, CANDIDATES));
        return reranker.get().rerank(query, candidates).stream().limit(limit).toList();
    }

    private List<RecipeMatch> find(
            Long userId, String query, RecipeFilter filter, Long[] withoutIngredients, int limit) {
        return switch (searchMode) {
            case VECTOR -> findNearest(userId, query, filter, withoutIngredients, limit);
            case FULL_TEXT -> findByWords(userId, query, filter, withoutIngredients, limit);
            case HYBRID -> {
                int candidates = Math.max(limit, CANDIDATES);
                yield RankFusion.fuse(
                        List.of(findNearest(userId, query, filter, withoutIngredients, candidates),
                                findByWords(userId, query, filter, withoutIngredients, candidates)),
                        limit);
            }
        };
    }

    private List<RecipeMatch> findNearest(
            Long userId, String query, RecipeFilter filter, Long[] withoutIngredients, int limit) {
        return recipeRepository.findNearest(
                userId, embeddingModel.embed(queryPrefix + query), embeddingModelName, filter, withoutIngredients, limit);
    }

    private List<RecipeMatch> findByWords(
            Long userId, String query, RecipeFilter filter, Long[] withoutIngredients, int limit) {
        return recipeRepository.findByWords(userId, FullTextQuery.of(query), filter, withoutIngredients, limit);
    }

    /** Klucze importu według id przepisu, {@code null} dla przepisów dodanych bez importu. */
    public Map<Long, String> findImportKeys() {
        return recipeRepository.findImportKeys();
    }

    /** Tytuły przepisów widocznych dla użytkownika, według id. */
    public Map<Long, String> findTitles(Long userId) {
        return recipeRepository.findTitles(userId);
    }

    /** Przepisy, które dodał użytkownik. */
    public Set<Long> findOwnIds(long userId) {
        return recipeRepository.findOwnIds(userId);
    }

    /** Cudzy przepis zachowuje się tak, jakby nie istniał. */
    public Optional<Recipe> findById(Long userId, long id) {
        return recipeRepository.findById(userId, id);
    }
}
