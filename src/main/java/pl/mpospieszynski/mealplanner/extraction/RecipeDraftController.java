package pl.mpospieszynski.mealplanner.extraction;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import pl.mpospieszynski.mealplanner.account.AccountService;
import pl.mpospieszynski.mealplanner.extraction.PageFetcher.PageUnavailableException;
import pl.mpospieszynski.mealplanner.usage.UsageKind;
import pl.mpospieszynski.mealplanner.usage.UsageLimiter;

@RestController
@RequestMapping("/api/recipe-drafts")
class RecipeDraftController {

    private static final Logger LOG = LoggerFactory.getLogger(RecipeDraftController.class);

    private final RecipeExtractor recipeExtractor;
    private final UsageLimiter usageLimiter;
    private final AccountService accountService;

    RecipeDraftController(
            RecipeExtractor recipeExtractor, UsageLimiter usageLimiter, AccountService accountService) {
        this.recipeExtractor = recipeExtractor;
        this.usageLimiter = usageLimiter;
        this.accountService = accountService;
    }

    record NewDraft(@NotBlank @Size(max = RecipeExtractor.MAX_LENGTH) String text) {
    }

    record NewLinkDraft(@NotBlank @Size(max = 2000) String url) {
    }

    /** Tylko odczytuje przepis. Zapisuje go osobno {@code POST /api/recipes}, gdy użytkownik wszystko sprawdzi. */
    @PostMapping
    RecipeDraft extract(@Valid @RequestBody NewDraft draft, @AuthenticationPrincipal OidcUser user) {
        usageLimiter.use(accountService.getId(user), UsageKind.AI_REQUEST);
        return recipeExtractor.extract(draft.text());
    }

    /** Odczytuje przepis ze strony. Powód niepowodzenia jest tylko w logach, bo mógłby zdradzić coś o sieci serwera. */
    @PostMapping("/from-link")
    RecipeDraft extractFromLink(@Valid @RequestBody NewLinkDraft draft, @AuthenticationPrincipal OidcUser user) {
        usageLimiter.use(accountService.getId(user), UsageKind.AI_REQUEST);
        try {
            return recipeExtractor.extractFromLink(draft.url());
        } catch (PageUnavailableException exception) {
            LOG.info("Recipe page not read: {}", exception.getMessage());
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Page cannot be read");
        }
    }

    /** Odczytuje przepisy ze zdjęcia (JPEG, PNG) lub PDF-a. Rodzaj pliku rozpoznaje po treści, a samego pliku nie zapisuje. */
    @PostMapping(path = "/from-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    List<RecipeDraft> extractFromFile(@RequestPart MultipartFile file, @AuthenticationPrincipal OidcUser user)
            throws IOException {
        usageLimiter.use(accountService.getId(user), UsageKind.AI_REQUEST);
        try {
            return recipeExtractor.extractFromFile(file.getBytes());
        } catch (UnreadableFileException exception) {
            LOG.info("Recipe file not read: {}", exception.getMessage());
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "File cannot be read");
        }
    }
}
