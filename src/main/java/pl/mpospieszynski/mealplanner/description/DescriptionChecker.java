package pl.mpospieszynski.mealplanner.description;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import pl.mpospieszynski.mealplanner.catalog.Recipe;
import pl.mpospieszynski.mealplanner.description.PlanDescriber.Sentence;
import pl.mpospieszynski.mealplanner.text.PolishWords;

/**
 * Sprawdza, czy opis mówi tylko o przepisach z planu, a składnik nazwany w zdaniu jest w każdym wskazanym daniu,
 * bo zdanie zwykle twierdzi, że łączy je wszystkie. Nie ocenia stylu ani sensu zdań.
 */
class DescriptionChecker {

    /** Początki słów, których model nie może użyć: za zdrowie i alergie odpowiadają dane, a nie opis. */
    private static final List<String> FORBIDDEN = List.of(
            "alerg", "uczul", "bezglut", "bezpieczn", "nietoler", "zdrow", "diet", "kalor", "odchudz", "odzywcz");

    private final Map<Long, Recipe> planned;
    private final Map<Long, String> allTitles;
    private final Map<String, String> ingredientNames;

    DescriptionChecker(Map<Long, Recipe> planned, Map<Long, String> allTitles, Map<String, String> ingredientNames) {
        this.planned = planned;
        this.allTitles = allTitles;
        this.ingredientNames = ingredientNames;
    }

    /** Pusta lista oznacza, że opis jest poprawny. */
    List<String> findProblems(List<Sentence> sentences) {
        if (sentences.isEmpty()) {
            return List.of("opis jest pusty");
        }
        List<String> problems = new ArrayList<>();
        sentences.forEach(sentence -> check(sentence, problems));
        return problems.stream().distinct().toList();
    }

    private void check(Sentence sentence, List<String> problems) {
        List<String> words = PolishWords.split(sentence.text());
        if (words.isEmpty()) {
            problems.add("zdanie jest puste");
            return;
        }
        if (sentence.text().chars().anyMatch(Character::isDigit)) {
            problems.add("w tekście są cyfry");
        }
        words.stream()
                .filter(word -> FORBIDDEN.stream().anyMatch(word::startsWith))
                .forEach(word -> problems.add("niedozwolone słowo: " + word));
        if (sentence.recipeIds().isEmpty()) {
            problems.add("zdanie nie wskazuje żadnego dania");
        }
        List<Recipe> cited = new ArrayList<>();
        for (Long id : sentence.recipeIds()) {
            Recipe recipe = planned.get(id);
            if (recipe == null) {
                problems.add("dania o id " + id + " nie ma w planie");
            } else {
                cited.add(recipe);
            }
        }

        List<String> stems = PolishWords.stems(sentence.text());
        List<List<String>> citedTitles = cited.stream().map(recipe -> PolishWords.stems(recipe.title())).toList();
        allTitles.values().stream()
                .distinct()
                .filter(title -> contains(stems, PolishWords.stems(title)))
                .filter(title -> citedTitles.stream().noneMatch(other -> contains(other, PolishWords.stems(title))))
                .forEach(title -> problems.add("zdanie mówi o daniu „" + title + "”, ale nie ma go w recipeIds"));

        ingredientNames.forEach((nameOrAlias, name) -> {
            List<String> mention = PolishWords.stems(nameOrAlias);
            int inTitles = citedTitles.stream().mapToInt(title -> count(title, mention)).sum();
            if (count(stems, mention) > inTitles) {
                cited.stream()
                        .filter(recipe -> !hasIngredient(recipe, name, mention))
                        .forEach(recipe -> problems.add(
                                "w daniu „" + recipe.title() + "” nie ma składnika „" + nameOrAlias + "”"));
            }
        });
    }

    /** Nazwa może być częścią dłuższej: zdanie o maśle orzechowym zawiera też słowo "masło". */
    private static boolean hasIngredient(Recipe recipe, String name, List<String> mention) {
        return recipe.ingredients().stream().anyMatch(ingredient ->
                ingredient.name().equals(name) || contains(PolishWords.stems(ingredient.name()), mention));
    }

    private static int count(List<String> stems, List<String> part) {
        int count = 0;
        for (int start = 0; !part.isEmpty() && start + part.size() <= stems.size(); start++) {
            count += stems.subList(start, start + part.size()).equals(part) ? 1 : 0;
        }
        return count;
    }

    private static boolean contains(List<String> stems, List<String> part) {
        return !part.isEmpty() && Collections.indexOfSubList(stems, part) >= 0;
    }
}
