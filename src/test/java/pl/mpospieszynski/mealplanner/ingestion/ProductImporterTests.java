package pl.mpospieszynski.mealplanner.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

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
    private JsonMapper jsonMapper;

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
        jdbcClient.sql("delete from product").update();
        jdbcClient.sql("delete from ingredient").update();
    }

    /** Wodę bierzemy z kranu, więc nie ma produktu. */
    @Test
    void repositoryFileCoversAllIngredientsExceptWaterInBothStores() {
        jdbcClient.sql("delete from ingredient").update();
        for (JsonNode ingredient : jsonMapper.readTree(Path.of("data/ingredients.json").toFile())) {
            jdbcClient.sql("insert into ingredient (name) values (:name)")
                    .param("name", ingredient.get("name").asString())
                    .update();
        }

        assertThat(importer.importFile(Path.of("data/products.json")).skipped()).isEmpty();

        for (Store store : Store.values()) {
            assertThat(productService.findIngredientsMissingIn(store)).containsExactly("woda");
        }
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
        jdbcClient.sql("insert into ingredient (name) values ('masło extra')").update();
        importProducts(BUTTER.replace("\"masło\"", "\"masło extra\""));
        long id = jdbcClient.sql("select id from ingredient where name = 'masło'").query(Long.class).single();

        assertThat(mvc.put().uri("/api/ingredients/{id}/aliases/{alias}", id, "masło extra")).hasStatus2xxSuccessful();

        assertThat(products()).containsExactly("masło LIDL Masło 200 -");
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
