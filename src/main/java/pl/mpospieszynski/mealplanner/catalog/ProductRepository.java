package pl.mpospieszynski.mealplanner.catalog;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class ProductRepository {

    private final JdbcClient jdbcClient;

    ProductRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    void deleteAll() {
        jdbcClient.sql("delete from product").update();
    }

    /** Szuka składnika po nazwie lub odmianie. Zwraca {@code false}, gdy go nie ma. */
    boolean insert(NewProduct product) {
        return jdbcClient.sql("""
                        insert into product (ingredient_id, store, name, package_amount, package_unit,
                                             durable, estimated, price, price_date)
                        select id, :store, :name, :packageAmount, :packageUnit, :durable, :estimated,
                               cast(:price as numeric), cast(:priceDate as date)
                        from ingredient
                        where name = :ingredient
                           or id = (select a.ingredient_id from ingredient_alias a where a.name = :ingredient)
                        """)
                .param("ingredient", IngredientRepository.normalizeName(product.ingredient()))
                .param("store", product.store().name())
                .param("name", product.name())
                .param("packageAmount", product.packageAmount())
                .param("packageUnit", product.packageUnit().name())
                .param("durable", product.durable())
                .param("estimated", product.estimated())
                .param("price", product.price())
                .param("priceDate", product.priceDate())
                .update() == 1;
    }

    List<String> findIngredientsMissingIn(Store store) {
        return jdbcClient.sql("""
                        select name
                        from ingredient i
                        where not exists (select from product p where p.ingredient_id = i.id and p.store = :store)
                        order by name
                        """)
                .param("store", store.name())
                .query(String.class)
                .list();
    }
}
