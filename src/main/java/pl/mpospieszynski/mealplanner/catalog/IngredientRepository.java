package pl.mpospieszynski.mealplanner.catalog;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class IngredientRepository {

    private final JdbcClient jdbcClient;

    IngredientRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** Zwraca wszystkie składniki. Te z nieznanymi alergenami są pierwsze, bo wymagają uzupełnienia. */
    List<Ingredient> findAll() {
        return jdbcClient.sql("select id, name, allergens from ingredient order by allergens is not null, name")
                .query(IngredientRepository::toIngredient)
                .list();
    }

    /** Zastępuje całą listę alergenów. Zwraca pusty wynik, gdy nie ma takiego składnika. */
    Optional<Ingredient> updateAllergens(long id, Set<Allergen> allergens) {
        return jdbcClient.sql("""
                        update ingredient
                        set allergens = :allergens
                        where id = :id
                        returning id, name, allergens
                        """)
                .param("allergens", EnumArrays.toNames(allergens))
                .param("id", id)
                .query(IngredientRepository::toIngredient)
                .optional();
    }

    private static Ingredient toIngredient(ResultSet row, int rowNumber) throws SQLException {
        return new Ingredient(
                row.getLong("id"),
                row.getString("name"),
                EnumArrays.toSet(Allergen.class, row.getArray("allergens")));
    }
}
