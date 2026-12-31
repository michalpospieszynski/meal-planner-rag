package pl.mpospieszynski.mealplanner.description;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Recipe;
import pl.mpospieszynski.mealplanner.catalog.RecipeIngredient;
import pl.mpospieszynski.mealplanner.catalog.Unit;
import pl.mpospieszynski.mealplanner.description.PlanDescriber.Sentence;

class DescriptionCheckerTests {

    /** W bazie jest też szakszuka (3), której nie ma w planie, oraz masło, feta i jajko. */
    private final DescriptionChecker checker = new DescriptionChecker(
            Map.of(1L, recipe(1, "Krem z dyni", "dynia", "śmietana"),
                    2L, recipe(2, "Tosty z masłem orzechowym", "chleb żytni", "masło orzechowe", "dynia")),
            Map.of(1L, "Krem z dyni", 2L, "Tosty z masłem orzechowym", 3L, "Szakszuka"),
            Map.of("dynia", "dynia", "śmietana", "śmietana", "chleb żytni", "chleb żytni", "masło", "masło",
                    "masło orzechowe", "masło orzechowe", "feta", "feta", "ser feta", "feta", "jajko", "jajko"));

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            Krem z dyni i tosty z masłem orzechowym zużyją całą dynię.  | 1,2
            Kremowa zupa ze śmietaną rozgrzeje Cię wieczorem.           | 1
            Na tostach znajdziesz masło orzechowe.                      | 2
            """)
    void acceptsSentencesAboutCitedRecipes(String text, String ids) {
        assertThat(checker.findProblems(List.of(sentence(text, ids)))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            Krem posypiesz fetą.                      | 1   | nie ma składnika
            Krem z dyni zrobisz bez jajek.            | 1   | nie ma składnika
            Tosty podasz ze śmietaną.                 | 2   | nie ma składnika
            Szakszuka to dobry początek dnia.         | 1   | nie ma go w recipeIds
            Śmietana łączy krem z dyni i tosty.       | 1,2 | nie ma składnika
            Dynię i śmietanę zużyjesz w obu daniach.  | 1,2 | nie ma składnika
            Krem z dyni zjesz na obiad.               | 2   | nie ma go w recipeIds
            Krem z dyni zjesz na obiad.               | 1,3 | nie ma w planie
            Krem z dyni wystarczy na 2 dni.           | 1   | cyfry
            To zdrowy i lekki krem.                   | 1   | niedozwolone słowo
            Krem jest bezpieczny dla alergików.       | 1   | niedozwolone słowo
            """)
    void rejectsSentencesNotSupportedByPlan(String text, String ids, String problem) {
        assertThat(checker.findProblems(List.of(sentence(text, ids)))).anySatisfy(found ->
                assertThat(found).contains(problem));
    }

    @Test
    void rejectsEmptyDescription() {
        assertThat(checker.findProblems(List.of())).isNotEmpty();
        assertThat(checker.findProblems(List.of(new Sentence(" ", List.of(1L))))).isNotEmpty();
        assertThat(checker.findProblems(List.of(new Sentence("Smacznego!", null)))).isNotEmpty();
    }

    private static Sentence sentence(String text, String ids) {
        return new Sentence(text, Stream.of(ids.split(",")).map(Long::valueOf).toList());
    }

    private static Recipe recipe(long id, String title, String... ingredients) {
        return new Recipe(id, title, "Ugotuj.", 20, 2, Set.of(MealType.DINNER), Stream.of(ingredients)
                .map(name -> new RecipeIngredient(name, BigDecimal.TEN, Unit.GRAM, Set.of(), Set.of()))
                .toList());
    }
}
