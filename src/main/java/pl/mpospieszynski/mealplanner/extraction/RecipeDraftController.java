package pl.mpospieszynski.mealplanner.extraction;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recipe-drafts")
class RecipeDraftController {

    private final RecipeExtractor recipeExtractor;

    RecipeDraftController(RecipeExtractor recipeExtractor) {
        this.recipeExtractor = recipeExtractor;
    }

    /** Model przepisuje całe przygotowanie, więc przy dłuższym tekście jego odpowiedź bywała ucięta. */
    record NewDraft(@NotBlank @Size(max = 4000) String text) {
    }

    /** Tylko odczytuje przepis. Zapisuje go osobno {@code POST /api/recipes}, gdy użytkownik wszystko sprawdzi. */
    @PostMapping
    RecipeDraft extract(@Valid @RequestBody NewDraft draft) {
        return recipeExtractor.extract(draft.text());
    }
}
