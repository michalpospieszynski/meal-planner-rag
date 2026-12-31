package pl.mpospieszynski.mealplanner.extraction;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pl.mpospieszynski.mealplanner.extraction.PageFetcher.PageUnavailableException;

@RestController
@RequestMapping("/api/recipe-drafts")
class RecipeDraftController {

    private static final Logger LOG = LoggerFactory.getLogger(RecipeDraftController.class);

    private final RecipeExtractor recipeExtractor;

    RecipeDraftController(RecipeExtractor recipeExtractor) {
        this.recipeExtractor = recipeExtractor;
    }

    record NewDraft(@NotBlank @Size(max = RecipeExtractor.MAX_LENGTH) String text) {
    }

    record NewLinkDraft(@NotBlank @Size(max = 2000) String url) {
    }

    /** Tylko odczytuje przepis. Zapisuje go osobno {@code POST /api/recipes}, gdy użytkownik wszystko sprawdzi. */
    @PostMapping
    RecipeDraft extract(@Valid @RequestBody NewDraft draft) {
        return recipeExtractor.extract(draft.text());
    }

    /** Odczytuje przepis ze strony. Powód niepowodzenia jest tylko w logach, bo mógłby zdradzić coś o sieci serwera. */
    @PostMapping("/from-link")
    RecipeDraft extractFromLink(@Valid @RequestBody NewLinkDraft draft) {
        try {
            return recipeExtractor.extractFromLink(draft.url());
        } catch (PageUnavailableException exception) {
            LOG.info("Recipe page not read: {}", exception.getMessage());
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Page cannot be read");
        }
    }
}
