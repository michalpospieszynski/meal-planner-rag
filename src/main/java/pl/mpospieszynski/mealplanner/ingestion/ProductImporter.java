package pl.mpospieszynski.mealplanner.ingestion;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.catalog.NewProduct;
import pl.mpospieszynski.mealplanner.catalog.ProductService;
import tools.jackson.databind.json.JsonMapper;

/** Wczytuje katalog produktów z pliku JSON. Pole {@code barcode} w pliku wskazuje źródło i nie trafia do bazy. */
@Component
class ProductImporter {

    record Report(int saved, List<NewProduct> skipped) {
    }

    private final ProductService productService;
    private final JsonMapper jsonMapper;
    private final Validator validator;

    ProductImporter(ProductService productService, JsonMapper jsonMapper, Validator validator) {
        this.productService = productService;
        this.jsonMapper = jsonMapper;
        this.validator = validator;
    }

    /** Zastępuje cały katalog zawartością pliku. Jeden błąd odrzuca plik, a katalog się nie zmienia. */
    Report importFile(Path file) {
        List<NewProduct> products = List.of(jsonMapper.readValue(file.toFile(), NewProduct[].class));
        for (NewProduct product : products) {
            Set<ConstraintViolation<NewProduct>> violations = validator.validate(product);
            if (!violations.isEmpty()) {
                throw new ConstraintViolationException(product.toString(), violations);
            }
        }
        List<NewProduct> skipped = productService.replaceAll(products);
        return new Report(products.size() - skipped.size(), skipped);
    }
}
