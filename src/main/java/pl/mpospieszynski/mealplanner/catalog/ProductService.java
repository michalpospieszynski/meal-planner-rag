package pl.mpospieszynski.mealplanner.catalog;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /** Zastępuje cały katalog: albo wszystko, albo nic. Zwraca produkty pominięte, bo nie ma ich składnika. */
    @Transactional
    public List<NewProduct> replaceAll(List<NewProduct> products) {
        productRepository.deleteAll();
        return products.stream().filter(product -> !productRepository.insert(product)).toList();
    }

    /** Po jednym produkcie na składnik. */
    public List<Product> findByStore(Store store) {
        return productRepository.findByStore(store);
    }

    public List<String> findNamesToEstimate() {
        return productRepository.findNamesToEstimate(IngredientService.ESTIMATED_AT_ONCE);
    }

    /** Nic nie zmienia, gdy w czasie pytania modelu składnik zniknął, np. po połączeniu z innym. */
    public void saveEstimate(String name, PackageEstimate estimate) {
        productRepository.saveEstimate(name, estimate);
    }

    public List<String> findIngredientsNotConvertibleIn(Store store) {
        return productRepository.findIngredientsNotConvertibleIn(store);
    }

    public List<String> findIngredientsMissingIn(Store store) {
        return productRepository.findIngredientsMissingIn(store);
    }
}
