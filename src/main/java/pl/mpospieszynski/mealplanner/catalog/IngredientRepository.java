package pl.mpospieszynski.mealplanner.catalog;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class IngredientRepository {

    private static final String COLUMNS = """
            id, name, allergens, possible_allergens, food_groups, estimated_by,
            array(select a.name from ingredient_alias a where a.ingredient_id = ingredient.id order by a.name) as aliases
            """;

    private final JdbcClient jdbcClient;

    IngredientRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    static String normalizeName(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    /** Zwraca wszystkie składniki. Te z nieznanymi alergenami są pierwsze, bo wymagają uzupełnienia. */
    List<Ingredient> findAll() {
        return jdbcClient.sql("select " + COLUMNS + " from ingredient order by allergens is not null, name")
                .query(IngredientRepository::toIngredient)
                .list();
    }

    Optional<Ingredient> findById(long id) {
        return jdbcClient.sql("select " + COLUMNS + " from ingredient where id = :id")
                .param("id", id)
                .query(IngredientRepository::toIngredient)
                .optional();
    }

    Optional<Ingredient> findByNameOrAlias(String name) {
        return jdbcClient.sql("select " + COLUMNS + """
                         from ingredient
                        where name = :name
                           or id = (select a.ingredient_id from ingredient_alias a where a.name = :name)
                        """)
                .param("name", name)
                .query(IngredientRepository::toIngredient)
                .optional();
    }

    /** Zastępuje całą listę alergenów. Zwraca pusty wynik, gdy nie ma takiego składnika. */
    Optional<Ingredient> updateAllergens(long id, Set<Allergen> allergens) {
        return jdbcClient.sql("update ingredient set allergens = :allergens, estimated_by = null where id = :id returning " + COLUMNS)
                .param("allergens", EnumArrays.toNames(allergens))
                .param("id", id)
                .query(IngredientRepository::toIngredient)
                .optional();
    }

    /** Zastępuje całą listę alergenów zależnych od producenta. Zwraca pusty wynik, gdy nie ma takiego składnika. */
    Optional<Ingredient> updatePossibleAllergens(long id, Set<Allergen> allergens) {
        return jdbcClient.sql(
                        "update ingredient set possible_allergens = :allergens, estimated_by = null where id = :id returning " + COLUMNS)
                .param("allergens", EnumArrays.toNames(allergens))
                .param("id", id)
                .query(IngredientRepository::toIngredient)
                .optional();
    }

    /** Zapisuje alergeny zależne od producenta, tylko gdy nikt ich jeszcze nie sprawdził. */
    void fillUnknownPossibleAllergens(String name, Set<Allergen> allergens) {
        jdbcClient.sql("""
                        update ingredient set possible_allergens = :allergens
                        where name = :name and possible_allergens is null
                        """)
                .param("allergens", EnumArrays.toNames(allergens))
                .param("name", name)
                .update();
    }

    /** Zastępuje całą listę grup. Zwraca pusty wynik, gdy nie ma takiego składnika. */
    Optional<Ingredient> updateFoodGroups(long id, Set<FoodGroup> foodGroups) {
        return jdbcClient.sql("update ingredient set food_groups = :foodGroups, estimated_by = null where id = :id returning " + COLUMNS)
                .param("foodGroups", EnumArrays.toNames(foodGroups))
                .param("id", id)
                .query(IngredientRepository::toIngredient)
                .optional();
    }

    /** Zapisuje grupy, tylko gdy są nieznane. */
    void fillUnknownFoodGroups(String name, Set<FoodGroup> foodGroups) {
        jdbcClient.sql("update ingredient set food_groups = :foodGroups where name = :name and food_groups is null")
                .param("foodGroups", EnumArrays.toNames(foodGroups))
                .param("name", name)
                .update();
    }

    /** Dodaje składnik, chyba że nazwa jest już składnikiem albo odmianą innego. */
    void insertIfUnknown(String name) {
        jdbcClient.sql("""
                        insert into ingredient (name)
                        select :name
                        where not exists (select from ingredient_alias a where a.name = :name)
                        on conflict (name) do nothing
                        """)
                .param("name", name)
                .update();
    }

    /**
     * Zapisuje alergeny, tylko gdy są nieznane. Szuka po nazwie składnika, nie po odmianach, żeby alergeny
     * odmiany nie trafiły do innego składnika. Zwraca 1, gdy zapisał, a w przeciwnym razie 0.
     */
    int fillUnknownAllergens(String name, Set<Allergen> allergens) {
        return jdbcClient.sql("update ingredient set allergens = :allergens where name = :name and allergens is null")
                .param("allergens", EnumArrays.toNames(allergens))
                .param("name", name)
                .update();
    }

    void updateGramsPerPiece(String name, BigDecimal gramsPerPiece) {
        jdbcClient.sql("update ingredient set grams_per_piece = :gramsPerPiece where name = :name")
                .param("gramsPerPiece", gramsPerPiece)
                .param("name", name)
                .update();
    }

    void updateStaple(String name, boolean staple) {
        jdbcClient.sql("update ingredient set staple = :staple where name = :name")
                .param("staple", staple)
                .param("name", name)
                .update();
    }

    /** Nazwy bez alergenów, najdawniej dodane pierwsze. Bardzo długie pomija, bo to nie są nazwy składników. */
    List<String> findNamesToEstimate(int limit) {
        return jdbcClient.sql("""
                        select name from ingredient
                        where allergens is null and length(name) <= 100
                          and (estimate_after is null or estimate_after <= now())
                        order by estimate_attempts, id
                        limit :limit
                        """)
                .param("limit", limit)
                .query(String.class).list();
    }

    /**
     * Zapisuje szacunek modelu, tylko gdy alergeny nadal są nieznane. Alergeny zależne od producenta zostają niesprawdzone,
     * więc danie bez wykrytego alergenu dostaje ostrzeżenie. Zwraca {@code false}, gdy niczego nie zapisał.
     */
    boolean saveEstimate(String name, IngredientEstimate estimate) {
        return jdbcClient.sql("""
                        update ingredient
                        set allergens = :allergens, food_groups = coalesce(food_groups, :foodGroups),
                            grams_per_piece = coalesce(grams_per_piece, cast(:gramsPerPiece as numeric)), estimated_by = :model
                        where name = :name and allergens is null
                        """)
                .param("allergens", EnumArrays.toNames(estimate.allergens()))
                .param("foodGroups", EnumArrays.toNames(estimate.foodGroups()))
                .param("gramsPerPiece", estimate.gramsPerPiece())
                .param("model", estimate.model())
                .param("name", name)
                .update() == 1;
    }

    /** Składniki z szacunkiem modelu, o których agent składników jeszcze nie zdecydował. */
    List<Ingredient> findToRecognize(int limit) {
        return jdbcClient.sql("select " + COLUMNS + """
                         from ingredient
                        where estimated_by is not null
                          and (estimate_after is null or estimate_after <= now())
                          and not exists (select from ingredient_recognition r where r.ingredient_id = ingredient.id)
                        order by estimate_attempts, id
                        limit :limit
                        """)
                .param("limit", limit)
                .query(IngredientRepository::toIngredient)
                .list();
    }

    /**
     * Odkłada kolejne pytanie modelu o ten składnik. Następna próba po 5 minutach,
     * a każda kolejna po czasie 4 razy dłuższym, najwyżej po 2 tygodniach.
     */
    void postponeEstimate(String name) {
        jdbcClient.sql("""
                        update ingredient
                        set estimate_attempts = estimate_attempts + 1,
                            estimate_after = now() + interval '5 minutes' * power(4, least(estimate_attempts, 6))
                        where name = :name
                        """)
                .param("name", name)
                .update();
    }

    /** Usuwa szacunek modelu, żeby zastąpiły go sprawdzone dane. Danych od człowieka nie zmienia. */
    void clearEstimate(String name) {
        jdbcClient.sql("""
                        update ingredient
                        set allergens = null, food_groups = null, grams_per_piece = null, estimated_by = null
                        where name = :name and estimated_by is not null
                        """)
                .param("name", name)
                .update();
    }

    /**
     * Do końca transakcji wstrzymuje inne zmiany składników, także zapisy przepisów. Odczyty działają.
     * Bez tego równoległy zapis mógłby utworzyć składnik o nazwie właśnie dodawanej odmiany.
     */
    void blockChanges() {
        jdbcClient.sql("lock table ingredient in share row exclusive mode").update();
    }

    /**
     * Przenosi przepisy, odmiany i produkty na składnik docelowy, uzupełnia mu wagę sztuki, wartości odżywcze
     * oraz alergeny zależne od producenta i grupy, a zbędny składnik usuwa.
     * Przepisy da się potem znaleźć po nowej nazwie składnika.
     */
    void merge(long duplicateId, long targetId) {
        for (String table : List.of("recipe_ingredient", "ingredient_alias", "product")) {
            jdbcClient.sql("update " + table + " set ingredient_id = :targetId where ingredient_id = :duplicateId")
                    .param("targetId", targetId)
                    .param("duplicateId", duplicateId)
                    .update();
        }
        // Gdy składnik docelowy ma własne wartości odżywcze, te zbędnego znikają razem z nim.
        jdbcClient.sql("""
                        update ingredient_nutrition set ingredient_id = :targetId
                        where ingredient_id = :duplicateId
                          and not exists (select 1 from ingredient_nutrition where ingredient_id = :targetId)
                        """)
                .param("targetId", targetId)
                .param("duplicateId", duplicateId)
                .update();
        // Złączenie list pomija NULL, więc sprawdzone dane jednego składnika nie giną.
        jdbcClient.sql("""
                        update ingredient target
                        set grams_per_piece = coalesce(target.grams_per_piece, duplicate.grams_per_piece),
                            possible_allergens = target.possible_allergens || duplicate.possible_allergens,
                            food_groups = target.food_groups || duplicate.food_groups
                        from ingredient duplicate
                        where target.id = :targetId and duplicate.id = :duplicateId
                        """)
                .param("targetId", targetId)
                .param("duplicateId", duplicateId)
                .update();
        jdbcClient.sql("""
                        update recipe
                        set search_vector = recipe_search_vector(id)
                        where id in (select recipe_id from recipe_ingredient where ingredient_id = :targetId)
                        """)
                .param("targetId", targetId)
                .update();
        jdbcClient.sql("delete from ingredient where id = :duplicateId")
                .param("duplicateId", duplicateId)
                .update();
    }

    /** {@code model} to {@code null}, gdy odmianę dodał człowiek. */
    void insertAlias(String name, long ingredientId, String model) {
        jdbcClient.sql("insert into ingredient_alias (name, ingredient_id, model) values (:name, :ingredientId, :model)")
                .param("name", name)
                .param("ingredientId", ingredientId)
                .param("model", model)
                .update();
    }

    private static Ingredient toIngredient(ResultSet row, int rowNumber) throws SQLException {
        return new Ingredient(
                row.getLong("id"),
                row.getString("name"),
                EnumArrays.toSet(Allergen.class, row.getArray("allergens")),
                EnumArrays.toSet(Allergen.class, row.getArray("possible_allergens")),
                EnumArrays.toSet(FoodGroup.class, row.getArray("food_groups")),
                row.getString("estimated_by"),
                List.of((String[]) row.getArray("aliases").getArray()));
    }
}
