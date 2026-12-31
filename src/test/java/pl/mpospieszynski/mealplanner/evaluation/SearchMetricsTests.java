package pl.mpospieszynski.mealplanner.evaluation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Oczekiwane wartości policzone ręcznie ze wzorów. */
class SearchMetricsTests {

    private static final EvaluationQuery QUERY =
            new EvaluationQuery(1, "simple", "dev", "zupa", null, Map.of("a", 3, "b", 2, "c", 1));

    @Test
    void recallCountsOnlyGradesFromTwo() {
        assertThat(SearchMetrics.recall(QUERY, List.of("c", "a", "x", "b"), 4)).isEqualTo(1);
        assertThat(SearchMetrics.recall(QUERY, List.of("c", "a", "x", "b"), 3)).isEqualTo(0.5);
        assertThat(SearchMetrics.recall(QUERY, List.of("c", "x"), 20)).isZero();
    }

    @Test
    void reciprocalRankUsesFirstRelevantRecipe() {
        assertThat(SearchMetrics.reciprocalRank(QUERY, List.of("b", "a"), 10)).isEqualTo(1);
        assertThat(SearchMetrics.reciprocalRank(QUERY, List.of("c", "b"), 10)).isEqualTo(0.5);
        assertThat(SearchMetrics.reciprocalRank(QUERY, List.of("c", "b"), 1)).isZero();
    }

    @Test
    void ndcgIsOneForIdealOrder() {
        assertThat(SearchMetrics.ndcg(QUERY, List.of("a", "b", "c", "x"), 10)).isEqualTo(1);
        assertThat(SearchMetrics.ndcg(QUERY, List.of("x", "y"), 10)).isZero();
    }

    /** Idealnie: 7/1 + 3/1,58496 + 1/2 = 9,39279. Tutaj: 0 + 3/1,58496 + 7/2 = 5,39279. */
    @Test
    void ndcgDependsOnPositionAndGrade() {
        assertThat(SearchMetrics.ndcg(QUERY, List.of("x", "b", "a"), 10)).isCloseTo(0.57414, within(0.00001));
    }

    /** Ideał też liczymy tylko z pierwszych {@code k} miejsc: 7/1 = 7. */
    @Test
    void ndcgIgnoresResultsBelowLimit() {
        assertThat(SearchMetrics.ndcg(QUERY, List.of("b", "a"), 1)).isCloseTo(3.0 / 7, within(0.00001));
    }

    @Test
    void percentileUsesNearestRank() {
        List<Double> values = List.of(5.0, 1.0, 4.0, 2.0, 3.0);

        assertThat(SearchMetrics.percentile(values, 50)).isEqualTo(3);
        assertThat(SearchMetrics.percentile(values, 95)).isEqualTo(5);
        assertThat(SearchMetrics.percentile(List.of(7.0), 50)).isEqualTo(7);
    }
}
