package pl.mpospieszynski.mealplanner.catalog;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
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

    /** Zwykle wystarcza ułamek sekundy, ale po dłuższej przerwie Ollama najpierw wczytuje model. */
    private static final Duration EMBEDDING_LIMIT = Duration.ofSeconds(10);

    /** W pomiarach najwolniejszy reranker potrzebował do 4,5 s. */
    private static final Duration RERANKER_LIMIT = Duration.ofSeconds(15);

    private final RecipeRepository recipeRepository;
    private final IngredientService ingredientService;
    private final UsageLimiter usageLimiter;
    private final EmbeddingModel embeddingModel;
    private final Optional<RecipeReranker> reranker;
    private final SearchMode searchMode;
    private final boolean fallback;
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
            @Value("${mealplanner.search.fallback}") boolean fallback,
            @Value("${spring.ai.ollama.embedding.model}") String embeddingModelName,
            @Value("${mealplanner.embedding.include-ingredients}") boolean includeIngredients,
            @Value("${mealplanner.embedding.query-prefix}") String queryPrefix) {
        this.recipeRepository = recipeRepository;
        this.ingredientService = ingredientService;
        this.usageLimiter = usageLimiter;
        this.embeddingModel = embeddingModel;
        this.reranker = reranker;
        this.searchMode = searchMode;
        this.fallback = fallback;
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

    /** Usuwa przepisy z importu spoza listy kluczy razem z ich ocenami. Zwraca liczbę usuniętych. */
    public int deleteImportedExcept(Collection<String> importKeys) {
        return recipeRepository.deleteImportedExcept(importKeys);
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
        return search(userId, query, List.of(filter), limit).getFirst();
    }

    /**
     * Osobny wynik dla każdego filtra, np. dla każdego posiłku. O embedding zapytania pyta tylko raz.
     * Gdy model embeddingów nie działa, szuka po słowach, a gdy zawiedzie reranker, zostawia kolejność z wyszukiwania.
     */
    public List<List<RecipeMatch>> search(Long userId, String query, List<RecipeFilter> filters, int limit) {
        float[] embedding = searchMode == SearchMode.FULL_TEXT ? null : embedQuery(query);
        boolean rerank = reranker.isPresent();
        List<List<RecipeMatch>> results = new ArrayList<>();
        for (RecipeFilter filter : filters) {
            Long[] withoutIngredients = filter.withoutIngredients().stream()
                    .map(name -> ingredientService.getByNameOrAlias(name).id())
                    .toArray(Long[]::new);
            List<RecipeMatch> found = find(
                    userId, query, embedding, filter, withoutIngredients, rerank ? Math.max(limit, CANDIDATES) : limit);
            if (rerank) {
                Optional<List<RecipeMatch>> reranked = rerank(query, found);
                // Po awarii nie czeka na reranker przy kolejnych posiłkach.
                rerank = reranked.isPresent();
                found = reranked.orElse(found).stream().limit(limit).toList();
            }
            results.add(found);
        }
        return results;
    }

    /** Zwraca {@code null}, gdy model nie działa. */
    private float[] embedQuery(String query) {
        if (!fallback) {
            return embeddingModel.embed(queryPrefix + query);
        }
        return ModelCall.within(EMBEDDING_LIMIT, "embedding", () -> embeddingModel.embed(queryPrefix + query)).orElse(null);
    }

    private Optional<List<RecipeMatch>> rerank(String query, List<RecipeMatch> candidates) {
        RecipeReranker active = reranker.orElseThrow();
        return fallback
                ? ModelCall.within(RERANKER_LIMIT, "reranker", () -> active.rerank(query, candidates))
                : Optional.of(active.rerank(query, candidates));
    }

    private List<RecipeMatch> find(
            Long userId, String query, float[] embedding, RecipeFilter filter, Long[] withoutIngredients, int limit) {
        if (searchMode == SearchMode.FULL_TEXT) {
            return findByWords(userId, query, filter, withoutIngredients, limit);
        }
        if (embedding == null) {
            return recipeRepository.findAllByWords(userId, FullTextQuery.of(query), filter, withoutIngredients, limit);
        }
        if (searchMode == SearchMode.VECTOR) {
            return findNearest(userId, embedding, filter, withoutIngredients, limit);
        }
        int candidates = Math.max(limit, CANDIDATES);
        return RankFusion.fuse(
                List.of(findNearest(userId, embedding, filter, withoutIngredients, candidates),
                        findByWords(userId, query, filter, withoutIngredients, candidates)),
                limit);
    }

    private List<RecipeMatch> findNearest(
            Long userId, float[] embedding, RecipeFilter filter, Long[] withoutIngredients, int limit) {
        return recipeRepository.findNearest(userId, embedding, embeddingModelName, filter, withoutIngredients, limit);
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
