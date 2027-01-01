package pl.mpospieszynski.mealplanner.planning;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

@Service
public class SavedPlanService {

    static final int MAX_PLANS = 50;
    /** Największy plan z prawdziwych przepisów jest wielokrotnie mniejszy. Limit chroni bazę przed sztucznym. */
    static final int MAX_JSON_LENGTH = 1_000_000;

    private final SavedPlanRepository savedPlanRepository;
    private final JsonMapper jsonMapper;

    SavedPlanService(SavedPlanRepository savedPlanRepository, JsonMapper jsonMapper) {
        this.savedPlanRepository = savedPlanRepository;
        this.jsonMapper = jsonMapper;
    }

    List<SavedPlan.Summary> findAll(long userId) {
        return savedPlanRepository.findAll(userId);
    }

    SavedPlan get(long userId, UUID id) {
        return savedPlanRepository.find(userId, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Saved plan " + id + " not found"));
    }

    /**
     * Plan przysyła strona, bo serwer go nie pamięta, a ponowne obliczenie mogłoby dać inny. Widzi go tylko ta sama osoba.
     * Ostrzeżenia zdradzają jej alergeny, które mogą być danymi o zdrowiu, więc bez zgody z preferencji ich nie zapisuje.
     */
    @Transactional
    void save(long userId, UUID id, StorePlan plan) {
        if (!isComplete(plan)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Send the whole plan, as returned by /api/plans");
        }
        boolean consent = savedPlanRepository.lockAllergenConsent(userId);
        String json = jsonMapper.writeValueAsString(consent ? plan : withoutWarnings(plan));
        if (json.length() > MAX_JSON_LENGTH) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "The plan is too large");
        }
        if (!savedPlanRepository.save(userId, id, json, MAX_PLANS)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only " + MAX_PLANS + " plans can be saved");
        }
    }

    void delete(long userId, UUID id) {
        savedPlanRepository.delete(userId, id);
    }

    /** Po wycofaniu zgody na zapis alergenów usuwa ostrzeżenia z zapisanych już planów. */
    public void removeAllergenWarnings(long userId) {
        savedPlanRepository.removeWarnings(userId);
    }

    /** Tylko to, czego potrzebuje lista planów i strona. Resztę typów sprawdza odczyt JSON. */
    private static boolean isComplete(StorePlan saved) {
        MealPlan plan = saved.plan();
        return saved.store() != null
                && saved.nutrition() != null && !saved.nutrition().isEmpty()
                && plan != null
                && plan.meals() != null && !plan.meals().isEmpty()
                && plan.meals().stream().allMatch(meal -> meal != null
                        && meal.type() != null && meal.recipe() != null && meal.recipe().title() != null
                        && meal.portions() != null && !meal.portions().isEmpty())
                && plan.shoppingList() != null && plan.buyElsewhere() != null && plan.sharedProducts() != null
                && plan.leftovers() != null && plan.pantry() != null;
    }

    /** {@code null} to nieznane ostrzeżenia, a pusta lista oznaczałaby, że ich nie było. */
    private static StorePlan withoutWarnings(StorePlan saved) {
        MealPlan plan = saved.plan();
        return new StorePlan(saved.store(), saved.secondStore(), new MealPlan(
                plan.meals().stream()
                        .map(meal -> new MealPlan.Meal(meal.day(), meal.type(), meal.recipe(), meal.portions(), null))
                        .toList(),
                plan.shoppingList(), plan.buyElsewhere(), plan.sharedProducts(), plan.repeatedIngredients(), plan.leftovers(),
                plan.pantry(), plan.wastedPackages(), plan.cost()), saved.nutrition());
    }
}
