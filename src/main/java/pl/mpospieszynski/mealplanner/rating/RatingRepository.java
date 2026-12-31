package pl.mpospieszynski.mealplanner.rating;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class RatingRepository {

    private final JdbcClient jdbcClient;

    RatingRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    List<Rating> findAll(long userId) {
        return jdbcClient.sql("""
                        select recipe.id as recipe_id, recipe.title, recipe_rating.liked
                        from recipe_rating
                        join recipe on recipe.id = recipe_rating.recipe_id
                        where recipe_rating.user_id = :userId
                        order by recipe.title, recipe.id
                        """)
                .param("userId", userId)
                .query(Rating.class)
                .list();
    }

    void save(long userId, long recipeId, boolean liked) {
        jdbcClient.sql("""
                        insert into recipe_rating (user_id, recipe_id, liked)
                        values (:userId, :recipeId, :liked)
                        on conflict (user_id, recipe_id) do update set liked = excluded.liked
                        """)
                .param("userId", userId)
                .param("recipeId", recipeId)
                .param("liked", liked)
                .update();
    }

    void delete(long userId, long recipeId) {
        jdbcClient.sql("delete from recipe_rating where user_id = :userId and recipe_id = :recipeId")
                .param("userId", userId)
                .param("recipeId", recipeId)
                .update();
    }
}
