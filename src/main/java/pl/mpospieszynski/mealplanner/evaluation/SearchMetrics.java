package pl.mpospieszynski.mealplanner.evaluation;

import static pl.mpospieszynski.mealplanner.evaluation.EvaluationQuery.RELEVANT_GRADE;

import java.util.Comparator;
import java.util.List;

/** Miary jakości listy wyników. {@code found} to klucze przepisów od najlepszego. */
final class SearchMetrics {

    private SearchMetrics() {
    }

    /** Jaka część pasujących przepisów jest wśród pierwszych {@code k} wyników. */
    static double recall(EvaluationQuery query, List<String> found, int k) {
        long relevant = query.grades().values().stream().filter(grade -> grade >= RELEVANT_GRADE).count();
        long hits = found.stream().limit(k).filter(key -> query.grade(key) >= RELEVANT_GRADE).count();
        return (double) hits / relevant;
    }

    /** Odwrotność miejsca pierwszego pasującego przepisu: 1 dla pierwszego, 0,5 dla drugiego, 0 gdy go nie ma. */
    static double reciprocalRank(EvaluationQuery query, List<String> found, int k) {
        for (int index = 0; index < Math.min(k, found.size()); index++) {
            if (query.grade(found.get(index)) >= RELEVANT_GRADE) {
                return 1.0 / (index + 1);
            }
        }
        return 0;
    }

    /** Jakość kolejności względem idealnej (1). Wyższa ocena i wyższe miejsce liczą się bardziej. */
    static double ndcg(EvaluationQuery query, List<String> found, int k) {
        List<Integer> grades = found.stream().map(query::grade).toList();
        List<Integer> ideal = query.grades().values().stream().sorted(Comparator.reverseOrder()).toList();
        return dcg(grades, k) / dcg(ideal, k);
    }

    private static double dcg(List<Integer> grades, int k) {
        double sum = 0;
        for (int index = 0; index < Math.min(k, grades.size()); index++) {
            sum += (Math.pow(2, grades.get(index)) - 1) / (Math.log(index + 2) / Math.log(2));
        }
        return sum;
    }

    /** Najmniejsza wartość, od której nie jest większe co najmniej {@code percent} procent wartości. */
    static double percentile(List<Double> values, int percent) {
        List<Double> sorted = values.stream().sorted().toList();
        return sorted.get((int) Math.ceil(percent / 100.0 * sorted.size()) - 1);
    }
}
