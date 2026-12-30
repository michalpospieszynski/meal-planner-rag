package pl.mpospieszynski.mealplanner.catalog;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class RecipeRepository {

    private final JdbcClient jdbcClient;

    RecipeRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** Zapisuje przepis, jego składniki i embedding: albo wszystko, albo nic. */
    @Transactional
    Recipe save(NewRecipe newRecipe, float[] embedding, String embeddingModelName) {
        Recipe recipe = insertRecipe(newRecipe);
        insertIngredients(recipe.id(), newRecipe.ingredients());
        jdbcClient.sql("""
                        insert into recipe_embedding (recipe_id, model, embedding)
                        values (:recipeId, :model, cast(:embedding as vector))
                        """)
                .param("recipeId", recipe.id())
                .param("model", embeddingModelName)
                .param("embedding", Arrays.toString(embedding))
                .update();
        return withIngredients(recipe);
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

    private void insertIngredients(long recipeId, List<NewRecipeIngredient> ingredients) {
        String[] names = ingredients.stream()
                .map(ingredient -> normalize(ingredient.name()))
                .toArray(String[]::new);
        // Nowy składnik dostaje nieznane alergeny (NULL), istniejący się nie zmienia.
        // Stała kolejność zapobiega zakleszczeniu równoległych zapisów.
        jdbcClient.sql("""
                        insert into ingredient (name)
                        select distinct name from unnest(:names) as name order by name
                        on conflict (name) do nothing
                        """)
                .param("names", names)
                .update();
        for (int position = 0; position < names.length; position++) {
            jdbcClient.sql("""
                            insert into recipe_ingredient (recipe_id, position, ingredient_id, amount, unit)
                            select :recipeId, :position, id, :amount, :unit
                            from ingredient
                            where name = :name
                            """)
                    .param("recipeId", recipeId)
                    .param("position", position)
                    .param("amount", ingredients.get(position).amount())
                    .param("unit", ingredients.get(position).unit().name())
                    .param("name", names[position])
                    .update();
        }
    }

    private static String normalize(String ingredientName) {
        return ingredientName.strip().toLowerCase(Locale.ROOT);
    }

    Optional<Recipe> findById(long id) {
        return jdbcClient.sql("""
                        select id, title, instructions, total_time_minutes, servings, meal_types
                        from recipe
                        where id = :id
                        """)
                .param("id", id)
                .query(RecipeRepository::toRecipe)
                .optional()
                .map(this::withIngredients);
    }

    /** Zwraca przepisy o znaczeniu najbliższym zapytaniu, od najlepszego. Pomija wektory z innych modeli. */
    List<RecipeMatch> findNearest(float[] queryEmbedding, String embeddingModelName, int limit) {
        List<RecipeMatch> matches = jdbcClient.sql("""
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
        Map<Long, List<RecipeIngredient>> ingredients =
                findIngredients(matches.stream().map(match -> match.recipe().id()).toArray(Long[]::new));
        return matches.stream()
                .map(match -> new RecipeMatch(
                        match.recipe().withIngredients(ingredients.getOrDefault(match.recipe().id(), List.of())),
                        match.similarity()))
                .toList();
    }

    private Recipe withIngredients(Recipe recipe) {
        return recipe.withIngredients(findIngredients(recipe.id()).getOrDefault(recipe.id(), List.of()));
    }

    /** Jedno zapytanie dla wszystkich przepisów. Składniki są w kolejności z przepisu. */
    private Map<Long, List<RecipeIngredient>> findIngredients(Long... recipeIds) {
        record Row(long recipeId, RecipeIngredient ingredient) {
        }
        return jdbcClient.sql("""
                        select ri.recipe_id, i.name, trim_scale(ri.amount) as amount, ri.unit, i.allergens
                        from recipe_ingredient ri
                        join ingredient i on i.id = ri.ingredient_id
                        where ri.recipe_id = any (:recipeIds)
                        order by ri.recipe_id, ri.position
                        """)
                .param("recipeIds", recipeIds)
                .query((row, rowNumber) -> new Row(row.getLong("recipe_id"), toIngredient(row)))
                .stream()
                .collect(Collectors.groupingBy(Row::recipeId, Collectors.mapping(Row::ingredient, Collectors.toList())));
    }

    private static RecipeIngredient toIngredient(ResultSet row) throws SQLException {
        Array allergens = row.getArray("allergens");
        return new RecipeIngredient(
                row.getString("name"),
                row.getBigDecimal("amount"),
                Unit.valueOf(row.getString("unit")),
                allergens == null ? null : toEnumSet(Allergen.class, allergens));
    }

    private static Recipe toRecipe(ResultSet row, int rowNumber) throws SQLException {
        return new Recipe(
                row.getLong("id"),
                row.getString("title"),
                row.getString("instructions"),
                row.getInt("total_time_minutes"),
                row.getInt("servings"),
                toEnumSet(MealType.class, row.getArray("meal_types")),
                List.of());
    }

    private static <E extends Enum<E>> Set<E> toEnumSet(Class<E> type, Array names) throws SQLException {
        Set<E> values = EnumSet.noneOf(type);
        for (String name : (String[]) names.getArray()) {
            values.add(Enum.valueOf(type, name));
        }
        return values;
    }
}
