package pl.mpospieszynski.mealplanner.catalog;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tylko dla administratora.
 * Wątpliwą podpowiedź zatwierdza się przez dodanie odmiany: {@code PUT /api/ingredients/{id}/aliases/{alias}}.
 */
@RestController
@RequestMapping("/api/ingredients")
class IngredientRecognitionController {

    private final IngredientRecognitionService recognitionService;

    IngredientRecognitionController(IngredientRecognitionService recognitionService) {
        this.recognitionService = recognitionService;
    }

    @GetMapping("/recognitions")
    List<IngredientRecognition> getPending() {
        return recognitionService.findPending();
    }

    /** Może wywołać płatny model i od razu połączyć składniki. Zapisany wynik nie wymaga ponownego pytania modelu. */
    @PostMapping("/{id}/recognition")
    IngredientRecognition recognize(@PathVariable long id) {
        return recognitionService.recognize(id);
    }

    @PutMapping("/{id}/recognition/separate")
    IngredientRecognition markAsSeparate(@PathVariable long id) {
        return recognitionService.markAsSeparate(id);
    }
}
