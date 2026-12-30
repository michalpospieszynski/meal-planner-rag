package pl.mpospieszynski.mealplanner.catalog;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class RecipeRepository {

    private final JdbcClient jdbcClient;

    RecipeRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** Zapisuje przepis razem z embeddingiem: albo oba, albo nic. */
    @Transactional
    Recipe save(NewRecipe newRecipe, float[] embedding, String embeddingModelName) {
        Recipe recipe = insertRecipe(newRecipe);
        jdbcClient.sql("""
                        insert into recipe_embedding (recipe_id, model, embedding)
                        values (:recipeId, :model, cast(:embedding as vector))
                        """)
                .param("recipeId", recipe.id())
                .param("model", embeddingModelName)
                .param("embedding", Arrays.toString(embedding))
                .update();
        return recipe;
    }

    private Recipe insertRecipe(NewRecipe recipe) {
        return jdbcClient.sql("""
                        insert into recipe (title, instructions, total_time_minutes, servings, meal_types)
                        values (:title, :instructions, :totalTimeMinutes, :servings, :mealTypes)
                        returning id, title, instructions, total_time_minutes, servings, meal_types
                        """)
                .param("title", recipe.title())
                .param("instructions", recipe.instructions())
                .param("totalTimeMinutes", recipe.totalTimeMinutes())
                .param("servings", recipe.servings())
                .param("mealTypes", recipe.mealTypes().stream().map(MealType::name).toArray(String[]::new))
                .query(RecipeRepository::toRecipe)
                .single();
    }

    Optional<Recipe> findById(long id) {
        return jdbcClient.sql("""
                        select id, title, instructions, total_time_minutes, servings, meal_types
                        from recipe
                        where id = :id
                        """)
                .param("id", id)
                .query(RecipeRepository::toRecipe)
                .optional();
    }

    /** Zwraca przepisy o znaczeniu najbliższym zapytaniu, od najlepszego. Pomija wektory z innych modeli. */
    List<RecipeMatch> findNearest(float[] queryEmbedding, String embeddingModelName, int limit) {
        return jdbcClient.sql("""
                        select r.id, r.title, r.instructions, r.total_time_minutes, r.servings, r.meal_types,
                               1 - (e.embedding <=> cast(:queryEmbedding as vector)) as similarity
                        from recipe r
                        join recipe_embedding e on e.recipe_id = r.id
                        where e.model = :model
                        order by similarity desc, r.id
                        limit :limit
                        """)
                .param("queryEmbedding", Arrays.toString(queryEmbedding))
                .param("model", embeddingModelName)
                .param("limit", limit)
                .query((row, rowNumber) -> new RecipeMatch(toRecipe(row, rowNumber), row.getDouble("similarity")))
                .list();
    }

    private static Recipe toRecipe(ResultSet row, int rowNumber) throws SQLException {
        return new Recipe(
                row.getLong("id"),
                row.getString("title"),
                row.getString("instructions"),
                row.getInt("total_time_minutes"),
                row.getInt("servings"),
                toMealTypes((String[]) row.getArray("meal_types").getArray()));
    }

    private static Set<MealType> toMealTypes(String[] names) {
        Set<MealType> mealTypes = EnumSet.noneOf(MealType.class);
        for (String name : names) {
            mealTypes.add(MealType.valueOf(name));
        }
        return mealTypes;
    }
}
