package pl.mpospieszynski.mealplanner.catalog;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Łączy listy wyników metodą Reciprocal Rank Fusion. Liczy się tylko miejsce na liście,
 * bo punktów z różnych wyszukiwań nie da się porównać.
 */
final class RankFusion {

    /** Typowa wartość z publikacji o RRF. Łagodzi różnice między miejscami, żeby jedna lista nie zdominowała wyniku. */
    private static final int K = 60;

    private RankFusion() {
    }

    /**
     * Każda lista daje przepisowi {@code 1 / (60 + miejsce)} punktów, a przepis spoza listy nie dostaje nic.
     * Przepisy z ostrzeżeniem zostają za pewnymi. Przy równych punktach decyduje kolejność z pierwszej listy.
     */
    static List<RecipeMatch> fuse(List<List<RecipeMatch>> rankings, int limit) {
        Map<Long, RecipeMatch> fused = new LinkedHashMap<>();
        for (List<RecipeMatch> ranking : rankings) {
            for (int position = 0; position < ranking.size(); position++) {
                RecipeMatch match = ranking.get(position);
                double points = 1.0 / (K + position + 1);
                fused.merge(match.recipe().id(), match.withScore(points),
                        (first, second) -> first.withScore(first.score() + second.score()));
            }
        }
        return fused.values().stream()
                .sorted(Comparator.comparing((RecipeMatch match) -> !match.warnings().isEmpty())
                        .thenComparing(Comparator.comparingDouble(RecipeMatch::score).reversed()))
                .limit(limit)
                .toList();
    }
}
