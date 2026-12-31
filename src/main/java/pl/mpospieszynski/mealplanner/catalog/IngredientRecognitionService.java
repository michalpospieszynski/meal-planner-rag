package pl.mpospieszynski.mealplanner.catalog;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pl.mpospieszynski.mealplanner.catalog.IngredientRecognitionRepository.Row;
import pl.mpospieszynski.mealplanner.catalog.IngredientRecognizer.Answer;
import pl.mpospieszynski.mealplanner.catalog.IngredientRecognizer.Verdict;

/** Łączy składniki, gdy wynik nie budzi wątpliwości. Pozostałe wyniki czekają na decyzję człowieka. */
@Service
class IngredientRecognitionService {

    private static final Logger log = LoggerFactory.getLogger(IngredientRecognitionService.class);

    /** Tyle składników naraz pyta się model, żeby jedna runda nie trwała zbyt długo. */
    private static final int RECOGNIZED_AT_ONCE = 10;

    private final IngredientRepository ingredientRepository;
    private final IngredientService ingredientService;
    private final IngredientRecognitionRepository recognitionRepository;
    private final Optional<IngredientRecognizer> recognizer;

    IngredientRecognitionService(
            IngredientRepository ingredientRepository,
            IngredientService ingredientService,
            IngredientRecognitionRepository recognitionRepository,
            Optional<IngredientRecognizer> recognizer) {
        this.ingredientRepository = ingredientRepository;
        this.ingredientService = ingredientService;
        this.recognitionRepository = recognitionRepository;
        this.recognizer = recognizer;
    }

    List<IngredientRecognition> findPending() {
        return toRecognitions(recognitionRepository.findPending());
    }

    List<Ingredient> findToRecognize() {
        return ingredientRepository.findToRecognize(RECOGNIZED_AT_ONCE);
    }

    /** Pyta model tylko o składnik, który nie ma jeszcze wyniku. Nie blokuje bazy na czas odpowiedzi modelu. */
    IngredientRecognition recognize(long id) {
        List<Ingredient> ingredients = ingredientRepository.findAll();
        Ingredient ingredient = ingredients.stream()
                .filter(candidate -> candidate.id() == id)
                .findFirst()
                .orElseThrow(() -> notFound(id));
        if (recognitionRepository.findById(id).isEmpty()) {
            Row result = askModel(ingredient, ingredients.stream().filter(other -> other.id() != id).toList());
            try {
                recognitionRepository.insertIfAbsent(result);
            } catch (DataIntegrityViolationException exception) {
                throw changedMeanwhile();
            }
        }
        IngredientRecognition recognition = recognitionRepository.findById(id)
                .flatMap(row -> toRecognitions(List.of(row)).stream().findFirst())
                .orElseThrow(IngredientRecognitionService::changedMeanwhile);
        return recognition.verdict() == Verdict.SAME ? mergeIfSafe(recognition) : recognition;
    }

    /** Gdy alergeny się różnią, niczego nie łączy i zostawia wynik człowiekowi. */
    private IngredientRecognition mergeIfSafe(IngredientRecognition recognition) {
        Ingredient ingredient = recognition.ingredient();
        Ingredient suggested = recognition.suggested();
        try {
            Ingredient target = ingredientService.addAlias(suggested.id(), ingredient.name(), recognition.model());
            log.info("Model {} merged ingredient '{}' into '{}'",
                    recognition.model(), ingredient.name(), suggested.name());
            return new IngredientRecognition(ingredient, Verdict.SAME, target, recognition.model(), true);
        } catch (ResponseStatusException exception) {
            log.warn("Ingredient '{}' was not merged automatically: {}", ingredient.name(), exception.getReason());
            return recognition;
        }
    }

    /** Człowiek uznał, że to osobny składnik. Model nie będzie już o niego pytany. */
    IngredientRecognition markAsSeparate(long id) {
        Ingredient ingredient = ingredientRepository.findById(id).orElseThrow(() -> notFound(id));
        recognitionRepository.markAsSeparate(id);
        return new IngredientRecognition(ingredient, Verdict.NEW, null, null, false);
    }

    private Row askModel(Ingredient ingredient, List<Ingredient> others) {
        IngredientRecognizer model = recognizer.orElseThrow(() ->
                new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Ingredient recognition is disabled"));
        Answer answer = model.recognize(ingredient.name(), others.stream().map(Ingredient::name).toList());
        Long suggestedId = others.stream()
                .filter(other -> other.name().equals(answer.ingredient()))
                .map(Ingredient::id)
                .findFirst()
                .orElse(null);
        Verdict verdict = answer.verdict();
        if (verdict == Verdict.SAME && suggestedId == null) {
            log.warn("Model matched '{}' to unknown ingredient '{}'", ingredient.name(), answer.ingredient());
            verdict = Verdict.UNCERTAIN;
        }
        return new Row(ingredient.id(), verdict, verdict == Verdict.NEW ? null : suggestedId, model.model());
    }

    private List<IngredientRecognition> toRecognitions(List<Row> rows) {
        Map<Long, Ingredient> ingredients = ingredientRepository.findAll().stream()
                .collect(Collectors.toMap(Ingredient::id, Function.identity()));
        // Składnik mógł zostać połączony między zapytaniami. Jego wynik jest wtedy nieaktualny.
        return rows.stream()
                .filter(row -> ingredients.containsKey(row.ingredientId()))
                .filter(row -> row.suggestedId() == null || ingredients.containsKey(row.suggestedId()))
                .map(row -> new IngredientRecognition(
                        ingredients.get(row.ingredientId()),
                        row.verdict(),
                        row.suggestedId() == null ? null : ingredients.get(row.suggestedId()),
                        row.model(),
                        false))
                .toList();
    }

    private static ResponseStatusException notFound(long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Ingredient " + id + " not found");
    }

    private static ResponseStatusException changedMeanwhile() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Ingredients have changed, try again");
    }
}
