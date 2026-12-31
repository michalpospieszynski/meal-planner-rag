package pl.mpospieszynski.mealplanner.interpretation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pl.mpospieszynski.mealplanner.catalog.MealType;

class RequestedMealsTests {

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            plan posiłków na 3 dni dla 2 osób           |             | BREAKFAST,LUNCH,DINNER       | false
            plan na 3 dni z przekąską                   |             | BREAKFAST,LUNCH,SNACK,DINNER | false
            4 posiłki dziennie                          |             | BREAKFAST,LUNCH,SNACK,DINNER | false
            plan z czterema posiłkami                   |             | BREAKFAST,LUNCH,SNACK,DINNER | false
            3 posiłki i przekąska                       |             | BREAKFAST,LUNCH,SNACK,DINNER | false
            obiad i podwieczorek                        | LUNCH       | LUNCH,SNACK                  | false
            obiady i drugie śniadania                   | LUNCH       | LUNCH,SNACK                  | false
            plan na 3 dni bez przekąsek                 |             | BREAKFAST,LUNCH,DINNER       | false
            nie chcę przekąsek                          |             | BREAKFAST,LUNCH,DINNER       | false
            bez drugiego śniadania                      |             | BREAKFAST,LUNCH,DINNER       | false
            2 posiłki: obiad i kolacja                  | LUNCH,DINNER | LUNCH,DINNER                | false
            dwa posiłki dziennie                        |             | BREAKFAST,LUNCH,DINNER       | true
            5 posiłków dziennie z przekąskami           |             | BREAKFAST,LUNCH,SNACK,DINNER | true
            """)
    void addsSnackAndChecksNumberOfMeals(String text, String readByModel, String expected, boolean unclear) {
        RequestedMeals meals = RequestedMeals.read(text, parse(readByModel));

        assertThat(meals.meals()).containsExactlyElementsOf(parse(expected));
        assertThat(meals.unclear()).isEqualTo(unclear);
    }

    private static List<MealType> parse(String names) {
        return names == null ? List.of() : Arrays.stream(names.split(",")).map(MealType::valueOf).toList();
    }
}
