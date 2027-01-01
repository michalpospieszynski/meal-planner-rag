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
import pl.mpospieszynski.mealplanner.catalog.NutritionService;
import pl.mpospieszynski.mealplanner.catalog.ProductService;
import pl.mpospieszynski.mealplanner.catalog.Store;

/** Uruchamia import po starcie aplikacji, tylko w profilu {@code import}. */
@Component
@Profile("import")
class RecipeImportRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RecipeImportRunner.class);

    private final RecipeImporter importer;
    private final IngredientImporter ingredientImporter;
    private final ProductImporter productImporter;
    private final NutritionImporter nutritionImporter;
    private final IngredientService ingredientService;
    private final ProductService productService;
    private final NutritionService nutritionService;
    private final Path file;
    private final Path ingredientsFile;
    private final Path productsFile;
    private final Path nutritionFile;

    RecipeImportRunner(
            RecipeImporter importer,
            IngredientImporter ingredientImporter,
            ProductImporter productImporter,
            NutritionImporter nutritionImporter,
            IngredientService ingredientService,
            ProductService productService,
            NutritionService nutritionService,
            @Value("${mealplanner.import-file}") Path file,
            @Value("${mealplanner.import-ingredients-file}") Path ingredientsFile,
            @Value("${mealplanner.import-products-file}") Path productsFile,
            @Value("${mealplanner.import-nutrition-file}") Path nutritionFile) {
        this.importer = importer;
        this.ingredientImporter = ingredientImporter;
        this.productImporter = productImporter;
        this.nutritionImporter = nutritionImporter;
        this.ingredientService = ingredientService;
        this.productService = productService;
        this.nutritionService = nutritionService;
        this.file = file;
        this.ingredientsFile = ingredientsFile;
        this.productsFile = productsFile;
        this.nutritionFile = nutritionFile;
    }

    @Override
    public void run(ApplicationArguments args) {
        RecipeImporter.Report report = importer.importFile(file);
        warnAbout("Skipped recipes", report.errors());
        log.info("Import of {} finished: {} saved, {} deleted, {} skipped",
                file, report.saved(), report.deleted(), report.errors().size());

        int filled = ingredientImporter.importFile(ingredientsFile);
        log.info("Import of {} finished: allergens of {} ingredients filled in", ingredientsFile, filled);
        warnAbout("Ingredients with unknown allergens", ingredientService.findNamesWithUnknownAllergens());

        NutritionImporter.Report nutrition = nutritionImporter.importFile(nutritionFile);
        nutrition.skipped().forEach(item -> log.warn("Skipped nutrition: unknown ingredient {}", item.ingredient()));
        log.info("Import of {} finished: nutrition of {} ingredients saved", nutritionFile, nutrition.saved());
        warnAbout("Ingredients without nutrition", nutritionService.findIngredientsWithoutNutrition());

        ProductImporter.Report products = productImporter.importFile(productsFile);
        products.skipped().forEach(product ->
                log.warn("Skipped product {}: unknown ingredient {}", product.name(), product.ingredient()));
        log.info("Import of {} finished: {} products saved", productsFile, products.saved());
        for (Store store : Store.values()) {
            warnAbout("Ingredients without a product in " + store, productService.findIngredientsMissingIn(store));
            warnAbout("Ingredients with incompatible units in " + store,
                    productService.findIngredientsNotConvertibleIn(store));
        }
    }

    /** Nazwy tylko w debug: log wdrożenia jest publiczny, a wspólne przepisy serwera nie (ADR 0014). */
    private static void warnAbout(String problem, List<String> names) {
        if (!names.isEmpty()) {
            log.warn("{}: {}", problem, names.size());
            log.debug("{}: {}", problem, String.join(", ", names));
        }
    }
}
