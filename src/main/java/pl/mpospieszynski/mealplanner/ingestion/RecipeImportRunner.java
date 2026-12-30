package pl.mpospieszynski.mealplanner.ingestion;

import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.catalog.IngredientService;
import pl.mpospieszynski.mealplanner.catalog.ProductService;
import pl.mpospieszynski.mealplanner.catalog.Store;

/** Uruchamia import po starcie aplikacji, tylko w profilu {@code import}. */
@Component
@Profile("import")
class RecipeImportRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RecipeImportRunner.class);

    private final RecipeImporter importer;
    private final AllergenImporter allergenImporter;
    private final ProductImporter productImporter;
    private final IngredientService ingredientService;
    private final ProductService productService;
    private final Path file;
    private final Path allergensFile;
    private final Path productsFile;

    RecipeImportRunner(
            RecipeImporter importer,
            AllergenImporter allergenImporter,
            ProductImporter productImporter,
            IngredientService ingredientService,
            ProductService productService,
            @Value("${mealplanner.import-file}") Path file,
            @Value("${mealplanner.import-allergens-file}") Path allergensFile,
            @Value("${mealplanner.import-products-file}") Path productsFile) {
        this.importer = importer;
        this.allergenImporter = allergenImporter;
        this.productImporter = productImporter;
        this.ingredientService = ingredientService;
        this.productService = productService;
        this.file = file;
        this.allergensFile = allergensFile;
        this.productsFile = productsFile;
    }

    @Override
    public void run(ApplicationArguments args) {
        RecipeImporter.Report report = importer.importFile(file);
        report.errors().forEach(error -> log.error("Skipped {}", error));
        log.info("Import of {} finished: {} saved, {} skipped", file, report.saved(), report.errors().size());

        int filled = allergenImporter.importFile(allergensFile);
        log.info("Import of {} finished: allergens of {} ingredients filled in", allergensFile, filled);
        List<String> unknown = ingredientService.findNamesWithUnknownAllergens();
        if (!unknown.isEmpty()) {
            log.warn("Ingredients with unknown allergens: {}", String.join(", ", unknown));
        }

        ProductImporter.Report products = productImporter.importFile(productsFile);
        products.skipped().forEach(product ->
                log.warn("Skipped product {}: unknown ingredient {}", product.name(), product.ingredient()));
        log.info("Import of {} finished: {} products saved", productsFile, products.saved());
        for (Store store : Store.values()) {
            List<String> missing = productService.findIngredientsMissingIn(store);
            if (!missing.isEmpty()) {
                log.warn("Ingredients without a product in {}: {}", store, String.join(", ", missing));
            }
        }
    }
}
