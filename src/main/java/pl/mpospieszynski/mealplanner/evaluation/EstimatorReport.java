package pl.mpospieszynski.mealplanner.evaluation;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import pl.mpospieszynski.mealplanner.catalog.NewNutrition;

/** Raport z pomiaru szacowania składników w formacie Markdown. */
final class EstimatorReport {

    private EstimatorReport() {
    }

    static String render(List<EstimatorResult> results, String model, String usage, String date) {
        List<EstimatorResult> answered = results.stream().filter(result -> result.estimate() != null).toList();
        StringBuilder report = new StringBuilder("""
                # Szacowanie składników: `%s`

                Data: %s. %s

                | Miara | Wynik |
                |---|---|
                | Składniki z wiarygodną odpowiedzią | %d/%d |
                | Przeoczone alergeny | %d z %d |
                | Zbędne alergeny | %d |
                | Przeoczone grupy | %d z %d |
                | Zbędne grupy | %d |
                | Energia bliska (do 20%% lub 20 kcal) | %d/%d |
                | Waga sztuki bliska (do 30%%) | %d/%d |
                | Średni błąd: energia | %.0f kcal |
                | Średni błąd: białko, tłuszcz, węglowodany | %.1f g, %.1f g, %.1f g |

                ## Różnice
                | Składnik | Przeoczone | Zbędne | Energia w pliku i z modelu |
                |---|---|---|---|
                """.formatted(model, date, usage, answered.size(), results.size(),
                count(answered, EstimatorResult::missedAllergens), count(answered, result -> result.expected().allergens()),
                count(answered, EstimatorResult::extraAllergens),
                count(answered, EstimatorResult::missedGroups), count(answered, result -> result.expected().foodGroups()),
                count(answered, EstimatorResult::extraGroups),
                answered.stream().filter(EstimatorResult::energyIsClose).count(), answered.size(),
                answered.stream().filter(EstimatorResult::pieceIsClose).count(),
                answered.stream().filter(result -> result.expected().gramsPerPiece() != null).count(),
                error(answered, nutrition -> nutrition.energyKcal().doubleValue()),
                error(answered, nutrition -> nutrition.protein().doubleValue()),
                error(answered, nutrition -> nutrition.fat().doubleValue()),
                error(answered, nutrition -> nutrition.carbohydrates().doubleValue())));
        for (EstimatorResult result : results) {
            String name = result.expected().name();
            if (result.estimate() == null) {
                report.append("| %s | brak odpowiedzi | | |\n".formatted(name));
                continue;
            }
            String missed = join(result.missedAllergens(), result.missedGroups());
            String extra = join(result.extraAllergens(), result.extraGroups());
            if (!missed.isEmpty() || !extra.isEmpty() || !result.energyIsClose()) {
                report.append("| %s | %s | %s | %s |\n".formatted(name, missed, extra, result.energyIsClose() ? ""
                        : result.nutrition().energyKcal() + ", " + result.estimate().nutrition().energyKcal()));
            }
        }
        return report.toString().replace(System.lineSeparator(), "\n");
    }

    private static int count(List<EstimatorResult> results, Function<EstimatorResult, Collection<?>> values) {
        return results.stream().mapToInt(result -> values.apply(result).size()).sum();
    }

    private static double error(List<EstimatorResult> results, Function<NewNutrition, Double> value) {
        return results.stream()
                .mapToDouble(result -> Math.abs(value.apply(result.nutrition()) - value.apply(result.estimate().nutrition())))
                .average().orElse(0);
    }

    private static String join(Collection<?> allergens, Collection<?> groups) {
        String names = allergens.stream().map(Object::toString).collect(Collectors.joining(", "));
        String groupNames = groups.stream().map(group -> "grupa " + group).collect(Collectors.joining(", "));
        return names.isEmpty() || groupNames.isEmpty() ? names + groupNames : names + ", " + groupNames;
    }
}
