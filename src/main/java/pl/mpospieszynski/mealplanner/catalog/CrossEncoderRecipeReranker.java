package pl.mpospieszynski.mealplanner.catalog;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Wysyła całą listę do cross-encodera, który działa na serwerze Text Embeddings Inference (usługa {@code reranker}
 * w {@code compose.yml}). Punktacja to surowy wynik modelu: im wyższy, tym lepiej, może być ujemny.
 */
@Component
@ConditionalOnProperty(name = "mealplanner.search.reranker", havingValue = "cross-encoder")
class CrossEncoderRecipeReranker implements RecipeReranker {

    private record Request(String query, List<String> texts, @JsonProperty("raw_scores") boolean rawScores) {
    }

    /** Serwer zwraca wyniki od najlepszego, a {@code index} to miejsce tekstu w zapytaniu. */
    private record Rank(int index, double score) {
    }

    private final RestClient restClient;

    @Autowired
    CrossEncoderRecipeReranker(@Value("${mealplanner.search.cross-encoder.url}") String url) {
        this(RestClient.builder().baseUrl(url));
    }

    CrossEncoderRecipeReranker(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    @Override
    public List<RecipeMatch> rerank(String query, List<RecipeMatch> candidates) {
        if (candidates.isEmpty()) {
            return candidates;
        }
        List<String> texts = candidates.stream().map(match -> RecipeText.forReranking(match.recipe()).value()).toList();
        Rank[] ranks = restClient.post().uri("/rerank")
                .body(new Request(query, texts, true))
                .retrieve()
                .body(Rank[].class);
        if (ranks == null || ranks.length != candidates.size()) {
            throw new IllegalStateException("The reranker did not score every recipe");
        }
        return Arrays.stream(ranks)
                .sorted(Comparator.comparingInt(Rank::index)) // przy równych punktach zostaje kolejność z wyszukiwania
                .map(rank -> candidates.get(rank.index()).withScore(rank.score()))
                .sorted(RecipeMatch.BEST_FIRST)
                .toList();
    }
}
