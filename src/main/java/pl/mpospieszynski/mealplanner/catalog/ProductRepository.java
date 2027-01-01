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

    /** Po jednym produkcie na składnik: prawdziwy przed szacunkiem, potem najmniejsze opakowanie. */
    List<Product> findByStore(Store store) {
        return jdbcClient.sql("""
                        select distinct on (i.name)
                               i.name as ingredient, p.name, trim_scale(p.package_amount) as package_amount,
                               p.package_unit, i.grams_per_piece, n.grams_per_millilitre, p.durable, i.staple
                        from available_product p
                        join ingredient i on i.id = p.ingredient_id
                        left join ingredient_nutrition n on n.ingredient_id = i.id
                        where p.store = :store
                        order by i.name, p.estimated, p.package_amount, p.id
                        """)
                .param("store", store.name())
                .query((row, rowNumber) -> new Product(
                        store,
                        row.getString("ingredient"),
                        row.getString("name"),
                        row.getBigDecimal("package_amount"),
                        Unit.valueOf(row.getString("package_unit")),
                        row.getBigDecimal("grams_per_piece"),
                        row.getBigDecimal("grams_per_millilitre"),
                        row.getBoolean("durable"),
                        row.getBoolean("staple")))
                .list();
    }

    /**
     * Składniki, które mają produkt w sklepie, ale ilości z jakiegoś przepisu nie da się przeliczyć na opakowania.
     * Pasuje ta sama jednostka albo dwie, które da się przeliczyć na gramy.
     */
    List<String> findIngredientsNotConvertibleIn(Store store) {
        return jdbcClient.sql("""
                        select distinct i.name
                        from recipe_ingredient ri
                        join ingredient i on i.id = ri.ingredient_id
                        join available_product p on p.ingredient_id = i.id and p.store = :store
                        left join ingredient_nutrition n on n.ingredient_id = i.id
                        cross join lateral (values
                            ('GRAM', 1), ('PIECE', i.grams_per_piece), ('MILLILITRE', n.grams_per_millilitre)) used (unit, grams)
                        where used.unit = ri.unit
                          and not exists (
                            select from available_product q
                            join (values
                                ('GRAM', 1), ('PIECE', i.grams_per_piece), ('MILLILITRE', n.grams_per_millilitre)
                            ) sold (unit, grams) on sold.unit = q.package_unit
                            where q.ingredient_id = i.id
                              and q.store = :store
                              and (q.package_unit = ri.unit or used.grams is not null and sold.grams is not null))
                        order by i.name
                        """)
                .param("store", store.name())
                .query(String.class)
                .list();
    }

    List<String> findIngredientsMissingIn(Store store) {
        return jdbcClient.sql("""
                        select name
                        from ingredient i
                        where not exists (
                            select from available_product p where p.ingredient_id = i.id and p.store = :store)
                        order by name
                        """)
                .param("store", store.name())
                .query(String.class)
                .list();
    }

    /** Opisane już składniki bez produktu i bez szacunku opakowania. Kolejne próby odkłada to samo pole, co przy alergenach. */
    List<String> findNamesToEstimate(int limit) {
        return jdbcClient.sql("""
                        select name from ingredient i
                        where allergens is not null and length(name) <= 100
                          and (estimate_after is null or estimate_after <= now())
                          and not exists (select from product p where p.ingredient_id = i.id)
                          and not exists (select from package_estimate e where e.ingredient_id = i.id)
                        order by estimate_attempts, id
                        limit :limit
                        """)
                .param("limit", limit)
                .query(String.class)
                .list();
    }

    void saveEstimate(String name, PackageEstimate estimate) {
        jdbcClient.sql("""
                        insert into package_estimate (ingredient_id, model, package_amount, package_unit, durable)
                        select id, :model, cast(:amount as numeric), cast(:unit as text), cast(:durable as boolean)
                        from ingredient where name = :name
                        on conflict do nothing
                        """)
                .param("model", estimate.model())
                .param("amount", estimate.amount())
                .param("unit", estimate.unit() == null ? null : estimate.unit().name())
                .param("durable", estimate.durable())
                .param("name", name)
                .update();
    }
}
