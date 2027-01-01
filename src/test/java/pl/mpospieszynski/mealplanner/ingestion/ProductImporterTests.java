package pl.mpospieszynski.mealplanner.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;
import pl.mpospieszynski.mealplanner.catalog.NewProduct;
import pl.mpospieszynski.mealplanner.catalog.ProductService;
import pl.mpospieszynski.mealplanner.catalog.Store;

/** Bez {@code @Transactional}, bo sprawdza, czy błędny plik nie zmienia katalogu. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ProductImporterTests {

    private static final String BUTTER = """
            {"ingredient": "masło", "store": "LIDL", "name": "Masło", "packageAmount": 200, "packageUnit": "GRAM",
             "durable": false, "estimated": false, "barcode": "123"}
            """;

    @Autowired
    private ProductImporter importer;

    @Autowired
    private ProductService productService;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private MockMvcTester mvc;

    @TempDir
    private Path directory;

    @BeforeEach
    void insertIngredients() {
        jdbcClient.sql("""
                with butter as (insert into ingredient (name) values ('masło') returning id)
                insert into ingredient_alias (name, ingredient_id) select 'masełko', id from butter
                """).update();
        jdbcClient.sql("insert into ingredient (name) values ('ryż')").update();
    }

    @AfterEach
    void deleteAll() {
        jdbcClient.sql("delete from recipe").update();
        jdbcClient.sql("delete from product").update();
        jdbcClient.sql("delete from ingredient").update();
    }

    @Test
    void importReplacesWholeCatalog() throws IOException {
        importProducts(BUTTER, BUTTER.replace("LIDL", "BIEDRONKA"));
        assertThat(products()).containsExactly("masło BIEDRONKA Masło 200 -", "masło LIDL Masło 200 -");

        importProducts(BUTTER.replace("200", "250").replace("\"estimated\"",
                "\"price\": 7.99, \"priceDate\": \"2026-12-30\", \"estimated\""));
        assertThat(products()).containsExactly("masło LIDL Masło 250 7.99");
    }

    @Test
    void findsIngredientByAliasAndReportsUnknownOnes() throws IOException {
        ProductImporter.Report report = importProducts(
                BUTTER.replace("\"masło\"", "\"Masełko\""),
                BUTTER.replace("\"masło\"", "\"kawior\"").replace("Masło", "Kawior"));

        assertThat(report.saved()).isEqualTo(1);
        assertThat(report.skipped()).extracting(NewProduct::ingredient).containsExactly("kawior");
        assertThat(productService.findIngredientsMissingIn(Store.LIDL)).containsExactly("ryż");
        assertThat(productService.findIngredientsMissingIn(Store.BIEDRONKA)).containsExactly("masło", "ryż");
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "\"LIDL\"; \"ALDI\"",
            "200; 0",
            "\"GRAM\"; null",
            "\"durable\": false,; ''",
            "\"estimated\": false; \"estimated\": false, \"price\": 7.99",
            "\"barcode\"; \"barcode\""})
    void invalidOrDuplicatedProductKeepsPreviousCatalog(String valid, String invalid) throws IOException {
        importProducts(BUTTER);

        assertThatThrownBy(() -> importProducts(BUTTER, BUTTER.replace(valid, invalid)))
                .isInstanceOf(RuntimeException.class);

        assertThat(products()).containsExactly("masło LIDL Masło 200 -");
    }

    @Test
    void mergingIngredientsMovesProducts() throws IOException {
        jdbcClient.sql("insert into ingredient (name, grams_per_piece) values ('masło extra', 200)").update();
        importProducts(BUTTER.replace("\"masło\"", "\"masło extra\""));
        long id = jdbcClient.sql("select id from ingredient where name = 'masło'").query(Long.class).single();

        assertThat(mvc.put().uri("/api/ingredients/{id}/aliases/{alias}", id, "masło extra")).hasStatus2xxSuccessful();

        assertThat(products()).containsExactly("masło LIDL Masło 200 -");
        assertThat(jdbcClient.sql("select grams_per_piece from ingredient where id = :id").param("id", id)
                        .query(BigDecimal.class).single())
                .isEqualByComparingTo("200");
    }

    @ParameterizedTest
    @CsvSource({
            "GRAM, GRAM, , , true", "PIECE, PIECE, , , true", "PIECE, GRAM, , 1, false", "PIECE, GRAM, 200, , true",
            "GRAM, PIECE, 200, , true", "GRAM, PIECE, , 1, false", "MILLILITRE, GRAM, 200, , false",
            "GRAM, MILLILITRE, 200, , false", "MILLILITRE, GRAM, , 1, true", "GRAM, MILLILITRE, , 1, true",
            "PIECE, MILLILITRE, 200, 1, true"})
    void findsAmountsThatCannotBeConverted(
            String recipeUnit, String packageUnit, BigDecimal grams, BigDecimal gramsPerMillilitre, boolean convertible)
            throws IOException {
        importProducts(BUTTER.replace("GRAM", packageUnit));
        jdbcClient.sql("update ingredient set grams_per_piece = cast(:grams as numeric) where name = 'masło'")
                .param("grams", grams).update();
        jdbcClient.sql("""
                        insert into ingredient_nutrition (ingredient_id, energy_kcal, protein, fat, carbohydrates, fibre,
                                                          grams_per_millilitre, source, source_id)
                        select id, 1, 1, 1, 1, 1, cast(:grams as numeric), 'USDA', '1' from ingredient where name = 'masło'
                        """).param("grams", gramsPerMillilitre).update();
        jdbcClient.sql("""
                        with r as (insert into recipe (title, instructions, total_time_minutes, servings, meal_types)
                                   values ('Tost', 'Opiecz.', 5, 1, '{BREAKFAST}') returning id)
                        insert into recipe_ingredient (recipe_id, position, ingredient_id, amount, unit)
                        select r.id, 0, i.id, 1, :unit from r, ingredient i where i.name = 'masło'
                        """).param("unit", recipeUnit).update();

        assertThat(productService.findIngredientsNotConvertibleIn(Store.LIDL))
                .isEqualTo(convertible ? List.of() : List.of("masło"));
        assertThat(productService.findIngredientsNotConvertibleIn(Store.BIEDRONKA)).isEmpty();
    }

    private ProductImporter.Report importProducts(String... products) throws IOException {
        return importer.importFile(
                Files.writeString(directory.resolve("products.json"), "[" + String.join(",", products) + "]"));
    }

    private List<String> products() {
        return jdbcClient.sql("""
                        select i.name || ' ' || store || ' ' || p.name || ' ' || trim_scale(package_amount)
                               || ' ' || coalesce(price::text, '-')
                        from product p join ingredient i on i.id = ingredient_id
                        order by store
                        """)
                .query(String.class).list();
    }
}
