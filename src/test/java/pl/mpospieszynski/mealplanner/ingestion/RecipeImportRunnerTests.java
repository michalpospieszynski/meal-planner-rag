package pl.mpospieszynski.mealplanner.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import pl.mpospieszynski.mealplanner.catalog.IngredientService;
import pl.mpospieszynski.mealplanner.catalog.NutritionService;
import pl.mpospieszynski.mealplanner.catalog.ProductService;

@ExtendWith(OutputCaptureExtension.class)
class RecipeImportRunnerTests {

    private final RecipeImporter importer = mock();
    private final IngredientImporter ingredientImporter = mock();
    private final ProductImporter productImporter = mock();
    private final NutritionImporter nutritionImporter = mock();
    private final IngredientService ingredientService = mock();
    private final ProductService productService = mock();
    private final NutritionService nutritionService = mock();

    /** Log wdrożenia jest publiczny, a wspólne przepisy serwera nie. */
    @Test
    void logsCountsWithoutNames(CapturedOutput output) {
        given(importer.importFile(any())).willReturn(
                new RecipeImporter.Report(5, 0, List.of("recipe 1 (tajny-omlet): title must not be blank")));
        given(nutritionImporter.importFile(any())).willReturn(new NutritionImporter.Report(1, List.of()));
        given(productImporter.importFile(any())).willReturn(new ProductImporter.Report(1, List.of()));
        given(ingredientService.findNamesWithUnknownAllergens()).willReturn(List.of("tajny ser", "tajny sos"));
        given(nutritionService.findIngredientsWithoutNutrition()).willReturn(List.of("tajny ser"));
        given(productService.findIngredientsMissingIn(any())).willReturn(List.of("tajny ser", "tajny sos", "tajny chleb"));
        given(productService.findIngredientsNotConvertibleIn(any())).willReturn(List.of("tajny sos"));
        Path file = Path.of("plik.json");

        new RecipeImportRunner(importer, ingredientImporter, productImporter, nutritionImporter, ingredientService,
                productService, nutritionService, file, file, file, file).run(null);

        assertThat(output)
                .contains("5 saved, 0 deleted, 1 skipped", "Skipped recipes: 1", "Ingredients with unknown allergens: 2",
                        "Ingredients without nutrition: 1", "Ingredients without a product in LIDL: 3",
                        "Ingredients with incompatible units in LIDL: 1")
                .doesNotContain("tajny");
    }
}
