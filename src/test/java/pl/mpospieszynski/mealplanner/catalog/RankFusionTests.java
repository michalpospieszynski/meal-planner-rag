package pl.mpospieszynski.mealplanner.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RankFusionTests {

    private static final RecipeMatch A = match(1);
    private static final RecipeMatch B = match(2);
    private static final RecipeMatch C = match(3);

    @Test
    void recipeFoundByBothSearchesWins() {
        List<RecipeMatch> fused = RankFusion.fuse(List.of(List.of(A, B, C), List.of(C)), 10);

        assertThat(ids(fused)).containsExactly(3L, 1L, 2L);
        assertThat(fused.getFirst().score()).isCloseTo(1.0 / 63 + 1.0 / 61, within(1e-9));
        assertThat(fused.getLast().score()).isCloseTo(1.0 / 62, within(1e-9));
    }

    @Test
    void firstRankingDecidesTies() {
        assertThat(ids(RankFusion.fuse(List.of(List.of(B), List.of(A)), 10))).containsExactly(2L, 1L);
    }

    @Test
    void uncertainRecipeStaysBehindCertainOnes() {
        RecipeMatch uncertain =
                new RecipeMatch(A.recipe(), 1, List.of(new AllergenWarning("chleb", Set.of(Allergen.MILK))));

        List<RecipeMatch> fused = RankFusion.fuse(List.of(List.of(B, uncertain), List.of(uncertain)), 10);

        assertThat(ids(fused)).containsExactly(2L, 1L);
        assertThat(fused.getLast().warnings()).isEqualTo(uncertain.warnings());
    }

    @Test
    void limitsResultAndAcceptsEmptyRankings() {
        assertThat(ids(RankFusion.fuse(List.of(List.of(A, B), List.of()), 1))).containsExactly(1L);
        assertThat(RankFusion.fuse(List.of(List.of(), List.of()), 10)).isEmpty();
    }

    private static List<Long> ids(List<RecipeMatch> matches) {
        return matches.stream().map(match -> match.recipe().id()).toList();
    }

    private static RecipeMatch match(long id) {
        return new RecipeMatch(
                new Recipe(id, "Przepis " + id, "Zrób.", 10, 1, Set.of(MealType.DINNER), List.of()), 0.5, List.of());
    }
}
