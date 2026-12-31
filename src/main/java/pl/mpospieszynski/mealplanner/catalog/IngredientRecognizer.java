package pl.mpospieszynski.mealplanner.catalog;

import java.util.List;

/** Rozpoznaje, czy nowa nazwa oznacza jeden ze znanych składników. Sam niczego nie łączy. */
public interface IngredientRecognizer {

    Answer recognize(String name, List<String> knownIngredients);

    String model();

    /** {@code ingredient} to znany składnik albo {@code null}. Wywołujący musi sprawdzić, czy naprawdę istnieje. */
    record Answer(Verdict verdict, String ingredient) {
    }

    enum Verdict {
        SAME, NEW, UNCERTAIN
    }
}
