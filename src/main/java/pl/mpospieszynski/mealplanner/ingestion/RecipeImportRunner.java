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

/** Uruchamia import po starcie aplikacji, tylko w profilu {@code import}. */
@Component
@Profile("import")
class RecipeImportRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RecipeImportRunner.class);

    private final RecipeImporter importer;
    private final AllergenImporter allergenImporter;
    private final IngredientService ingredientService;
    private final Path file;
    private final Path allergensFile;

    RecipeImportRunner(
            RecipeImporter importer,
            AllergenImporter allergenImporter,
            IngredientService ingredientService,
            @Value("${mealplanner.import-file}") Path file,
            @Value("${mealplanner.import-allergens-file}") Path allergensFile) {
        this.importer = importer;
        this.allergenImporter = allergenImporter;
        this.ingredientService = ingredientService;
        this.file = file;
        this.allergensFile = allergensFile;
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
    }
}
