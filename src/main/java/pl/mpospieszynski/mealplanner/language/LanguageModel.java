package pl.mpospieszynski.mealplanner.language;

/** Model językowy, który odczytuje prośby i przepisy oraz opisuje plany. Wybiera go {@code mealplanner.language-model.provider}. */
public interface LanguageModel {

    /**
     * {@code schema} to JSON Schema odpowiedzi. Wynik i tak trzeba sprawdzić: może być pusty, np. po odmowie, albo ucięty.
     *
     * @throws RuntimeException gdy model nie odpowiada; API zamienia ją na odpowiedź 503
     */
    String answer(String instructions, String text, String schema);
}
