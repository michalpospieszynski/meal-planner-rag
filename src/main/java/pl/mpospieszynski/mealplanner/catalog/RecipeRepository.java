package pl.mpospieszynski.mealplanner.catalog;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class RecipeRepository {

    /** Przepisy wspólne i własne użytkownika. Gdy {@code userId} to {@code null}, tylko wspólne. */
    private static final String VISIBLE = "(r.owner_id is null or r.owner_id = cast(:userId as bigint))";

    /**
     * Twarde warunki, wspólne dla obu wyszukiwań. Alergeny i grupy nieznane traktujemy jak obecne,
     * więc składnik z NULL odrzuca przepis, gdy wykluczono jakikolwiek alergen lub jakąkolwiek grupę.
     */
    private static final String FILTER = VISIBLE + """
             and (not :onlyOwnRecipes or r.owner_id = cast(:userId as bigint))
            and r.total_time_minutes <= :maxTimeMinutes
            and r.meal_types @> cast(:mealTypes as text[])
            and not exists (
                select from recipe_ingredient ri
                join ingredient i on i.id = ri.ingredient_id
                where ri.recipe_id = r.id
                  and (i.id = any (:withoutIngredients)
                       or cardinality(:withoutAllergens) > 0
                           and (i.allergens is null or i.allergens && cast(:withoutAllergens as text[]))
                       or cardinality(:withoutGroups) > 0
                           and (i.food_groups is null or i.food_groups && cast(:withoutGroups as text[]))))
            """;

    /** Przepisy bez wątpliwości są pierwsze. Pozostałe tylko uzupełniają wynik i dostają ostrzeżenie. */
    private static final String ORDER = """
            order by cardinality(:withoutAllergens) > 0 and exists (
                         select from recipe_ingredient ri
                         join ingredient i on i.id = ri.ingredient_id
                         where ri.recipe_id = r.id
                           and (i.possible_allergens is null
                                or i.possible_allergens && cast(:withoutAllergens as text[]))),
                     score desc, r.id
            limit :limit
            """;

    private final JdbcClient jdbcClient;

    RecipeRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /**
     * Zapisuje przepis, jego składniki i embedding: albo wszystko, albo nic.
     * {@code ownerId} równy {@code null} oznacza przepis wspólny.
     * Przepis z istniejącym {@code importKey} zostaje zastąpiony, ale zachowuje swoje id.
     */
    @Transactional
    Recipe save(String importKey, Long ownerId, NewRecipe newRecipe, RecipeEmbedding embedding) {
        Recipe recipe = upsertRecipe(importKey, ownerId, newRecipe);
        jdbcClient.sql("delete from recipe_ingredient where recipe_id = :recipeId")
                .param("recipeId", recipe.id())
                .update();
        insertIngredients(recipe.id(), newRecipe.ingredients());
        jdbcClient.sql("update recipe set search_vector = recipe_search_vector(id) where id = :recipeId")
                .param("recipeId", recipe.id())
                .update();
        saveEmbedding(recipe.id(), embedding);
        return withIngredients(recipe);
    }

    void saveEmbedding(long recipeId, RecipeEmbedding embedding) {
        jdbcClient.sql("""
                        insert into recipe_embedding (recipe_id, model, text_hash, embedding)
                        values (:recipeId, :model, :textHash, cast(:embedding as vector))
                        on conflict (recipe_id) do update
                        set model = excluded.model, text_hash = excluded.text_hash, embedding = excluded.embedding
                        """)
                .param("recipeId", recipeId)
                .param("model", embedding.model())
                .param("textHash", embedding.textHash())
                .param("embedding", Arrays.toString(embedding.vector()))
                .update();
    }

    /** Skróty tekstów, z których powstały embeddingi danego modelu. Pomija embeddingi bez zapisanego skrótu. */
    Map<Long, String> findTextHashes(String embeddingModelName) {
        record Row(long recipeId, String textHash) {
        }
        return jdbcClient.sql("""
                        select recipe_id, text_hash
                        from recipe_embedding
                        where model = :model and text_hash is not null
                        """)
                .param("model", embeddingModelName)
                .query(Row.class)
                .list()
                .stream()
                .collect(Collectors.toMap(Row::recipeId, Row::textHash));
    }

    /** Teksty wszystkich przepisów, także prywatnych, z których powinny powstać embeddingi. */
    Map<Long, RecipeText> findTexts(boolean includeIngredients) {
        record Row(long id, String title, String instructions, String[] ingredients) {

            RecipeText text(boolean includeIngredients) {
                return includeIngredients
                        ? RecipeText.withIngredients(title, List.of(ingredients), instructions)
                        : RecipeText.of(title, instructions);
            }
        }
        return jdbcClient.sql("""
                        select r.id, r.title, r.instructions,
                               array(select i.name
                                     from recipe_ingredient ri
                                     join ingredient i on i.id = ri.ingredient_id
                                     where ri.recipe_id = r.id
                                     order by ri.position) as ingredients
                        from recipe r
                        """)
                .query((row, rowNumber) -> new Row(
                        row.getLong("id"),
                        row.getString("title"),
                        row.getString("instructions"),
                        (String[]) row.getArray("ingredients").getArray()))
                .list()
                .stream()
                .collect(Collectors.toMap(Row::id, row -> row.text(includeIngredients)));
    }

    /** Usuwa przepisy z importu, których klucza nie ma na liście. Przepisów dodanych w aplikacji nie rusza. */
    int deleteImportedExcept(Collection<String> importKeys) {
        return jdbcClient.sql("delete from recipe where import_key is not null and import_key <> all (:importKeys)")
                .param("importKeys", importKeys.toArray(String[]::new))
                .update();
    }

    private Recipe upsertRecipe(String importKey, Long ownerId, NewRecipe recipe) {
        return jdbcClient.sql("""
                        insert into recipe
                            (import_key, owner_id, title, instructions, total_time_minutes, servings, meal_types)
                        values (:importKey, :ownerId, :title, :instructions, :totalTimeMinutes, :servings, :mealTypes)
                        on conflict (import_key) do update
                        set title = excluded.title,
                            instructions = excluded.instructions,
                            total_time_minutes = excluded.total_time_minutes,
                            servings = excluded.servings,
                            meal_types = excluded.meal_types
                        returning id, title, instructions, total_time_minutes, servings, meal_types
                        """)
                .param("importKey", importKey)
                .param("ownerId", ownerId)
                .param("title", recipe.title())
                .param("instructions", recipe.instructions())
                .param("totalTimeMinutes", recipe.totalTimeMinutes())
                .param("servings", recipe.servings())
                .param("mealTypes", EnumArrays.toNames(recipe.mealTypes()))
                .query(RecipeRepository::toRecipe)
                .single();
    }

    private void insertIngredients(long recipeId, List<NewRecipeIngredient> ingredients) {
        String[] names = ingredients.stream()
                .map(ingredient -> IngredientRepository.normalizeName(ingredient.name()))
                .toArray(String[]::new);
        // Znana odmiana nie tworzy składnika. Nowy składnik dostaje nieznane alergeny (NULL), istniejący się nie zmienia.
        // Stała kolejność zapobiega zakleszczeniu równoległych zapisów.
        jdbcClient.sql("""
                        insert into ingredient (name)
                        select distinct n.name
                        from unnest(:names) as n(name)
                        where not exists (select from ingredient_alias a where a.name = n.name)
                        order by n.name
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
                               or id = (select a.ingredient_id from ingredient_alias a where a.name = :name)
                            """)
                    .param("recipeId", recipeId)
                    .param("position", position)
                    .param("amount", ingredients.get(position).amount())
                    .param("unit", ingredients.get(position).unit().name())
                    .param("name", names[position])
                    .update();
        }
    }

    Map<Long, String> findTitles(Long userId) {
        Map<Long, String> titles = new HashMap<>();
        jdbcClient.sql("select r.id, r.title from recipe r where " + VISIBLE)
                .param("userId", userId)
                .query(row -> {
                    titles.put(row.getLong("id"), row.getString("title"));
                });
        return titles;
    }

    Set<Long> findOwnIds(long userId) {
        return jdbcClient.sql("select id from recipe where owner_id = :userId")
                .param("userId", userId)
                .query(Long.class)
                .set();
    }

    Optional<Recipe> findById(Long userId, long id) {
        return jdbcClient.sql("""
                        select r.id, r.title, r.instructions, r.total_time_minutes, r.servings, r.meal_types
                        from recipe r
                        where r.id = :id and
                        """ + VISIBLE)
                .param("userId", userId)
                .param("id", id)
                .query(RecipeRepository::toRecipe)
                .optional()
                .map(this::withIngredients);
    }

    Map<Long, String> findImportKeys() {
        Map<Long, String> keys = new HashMap<>();
        jdbcClient.sql("select id, import_key from recipe")
                .query(row -> {
                    keys.put(row.getLong("id"), row.getString("import_key"));
                });
        return keys;
    }

    /**
     * Zwraca przepisy o znaczeniu najbliższym zapytaniu, od najlepszego. Pomija wektory z innych modeli.
     * {@code withoutIngredients} to id składników z filtra.
     */
    List<RecipeMatch> findNearest(
            Long userId, float[] queryEmbedding, String embeddingModelName,
            RecipeFilter filter, Long[] withoutIngredients, int limit) {
        return search("""
                        select r.id, r.title, r.instructions, r.total_time_minutes, r.servings, r.meal_types,
                               1 - (e.embedding <=> cast(:queryEmbedding as vector)) as score
                        from recipe r
                        join recipe_embedding e on e.recipe_id = r.id
                        where e.model = :model and
                        """,
                Map.of("queryEmbedding", Arrays.toString(queryEmbedding), "model", embeddingModelName),
                userId, filter, withoutIngredients, limit);
    }

    /**
     * Zwraca przepisy, które zawierają choć jedno słowo z zapytania w dowolnej odmianie, od najlepszego.
     * {@code query} to wynik {@link FullTextQuery#of}, a {@code withoutIngredients} to id składników z filtra.
     */
    List<RecipeMatch> findByWords(
            Long userId, String query, RecipeFilter filter, Long[] withoutIngredients, int limit) {
        return search("""
                        select r.id, r.title, r.instructions, r.total_time_minutes, r.servings, r.meal_types,
                               ts_rank(r.search_vector, q.words) as score
                        from recipe r
                        cross join to_tsquery('polish', :query) as q(words)
                        where r.search_vector @@ q.words and
                        """,
                Map.of("query", query), userId, filter, withoutIngredients, limit);
    }

    /**
     * Najpierw przepisy ze słowami z zapytania, a za nimi pozostałe, które spełniają filtr. Bez nich prośba,
     * której słów nie ma w żadnym przepisie, nie dałaby planu.
     */
    List<RecipeMatch> findAllByWords(
            Long userId, String query, RecipeFilter filter, Long[] withoutIngredients, int limit) {
        return search("""
                        select r.id, r.title, r.instructions, r.total_time_minutes, r.servings, r.meal_types,
                               ts_rank(r.search_vector, q.words) as score
                        from recipe r
                        cross join to_tsquery('polish', :query) as q(words)
                        where
                        """,
                Map.of("query", query), userId, filter, withoutIngredients, limit);
    }

    private List<RecipeMatch> search(
            String select, Map<String, ?> params,
            Long userId, RecipeFilter filter, Long[] withoutIngredients, int limit) {
        record Row(Recipe recipe, double score) {
        }
        List<Row> rows = jdbcClient.sql(select + FILTER + ORDER)
                .params(params)
                .param("userId", userId)
                .param("onlyOwnRecipes", filter.onlyOwnRecipes())
                .param("maxTimeMinutes", filter.maxTimeMinutes() == null ? Integer.MAX_VALUE : filter.maxTimeMinutes())
                .param("mealTypes", EnumArrays.toNames(filter.mealType() == null ? Set.of() : Set.of(filter.mealType())))
                .param("withoutIngredients", withoutIngredients)
                .param("withoutAllergens", EnumArrays.toNames(filter.withoutAllergens()))
                .param("withoutGroups", EnumArrays.toNames(filter.allExcludedGroups()))
                .param("limit", limit)
                .query((row, rowNumber) -> new Row(toRecipe(row, rowNumber), row.getDouble("score")))
                .list();
        Map<Long, List<RecipeIngredient>> ingredients =
                findIngredients(rows.stream().map(row -> row.recipe().id()).toArray(Long[]::new));
        return rows.stream()
                .map(row -> {
                    Recipe recipe =
                            row.recipe().withIngredients(ingredients.getOrDefault(row.recipe().id(), List.of()));
                    return new RecipeMatch(recipe, row.score(), warnings(recipe, filter.withoutAllergens()));
                })
                .toList();
    }

    private static List<AllergenWarning> warnings(Recipe recipe, Set<Allergen> withoutAllergens) {
        return recipe.ingredients().stream()
                .map(ingredient -> new AllergenWarning(ingredient.name(), ingredient.uncertainAmong(withoutAllergens)))
                .filter(warning -> !warning.allergens().isEmpty())
                .distinct()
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
                        select ri.recipe_id, i.name, trim_scale(ri.amount) as amount, ri.unit, i.allergens, i.possible_allergens
                        from recipe_ingredient ri
                        join ingredient i on i.id = ri.ingredient_id
                        where ri.recipe_id = any (:recipeIds)
                        order by ri.recipe_id, ri.position
                        """)
                .param("recipeIds", recipeIds)
                .query((row, rowNumber) -> new Row(row.getLong("recipe_id"), toIngredient(row)))
                .list()
                .stream()
                .collect(Collectors.groupingBy(Row::recipeId, Collectors.mapping(Row::ingredient, Collectors.toList())));
    }

    private static RecipeIngredient toIngredient(ResultSet row) throws SQLException {
        return new RecipeIngredient(
                row.getString("name"),
                row.getBigDecimal("amount"),
                Unit.valueOf(row.getString("unit")),
                EnumArrays.toSet(Allergen.class, row.getArray("allergens")),
                EnumArrays.toSet(Allergen.class, row.getArray("possible_allergens")));
    }

    private static Recipe toRecipe(ResultSet row, int rowNumber) throws SQLException {
        return new Recipe(
                row.getLong("id"),
                row.getString("title"),
                row.getString("instructions"),
                row.getInt("total_time_minutes"),
                row.getInt("servings"),
                EnumArrays.toSet(MealType.class, row.getArray("meal_types")),
                List.of());
    }
}
