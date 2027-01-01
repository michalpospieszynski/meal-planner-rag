package pl.mpospieszynski.mealplanner.preferences;

import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.catalog.IngredientService;
import pl.mpospieszynski.mealplanner.planning.SavedPlanService;

@Service
public class PreferencesService {

    private final PreferencesRepository preferencesRepository;
    private final IngredientService ingredientService;
    private final SavedPlanService savedPlanService;

    PreferencesService(
            PreferencesRepository preferencesRepository,
            IngredientService ingredientService,
            SavedPlanService savedPlanService) {
        this.preferencesRepository = preferencesRepository;
        this.ingredientService = ingredientService;
        this.savedPlanService = savedPlanService;
    }

    public Preferences find(long userId) {
        return preferencesRepository.find(userId).orElse(Preferences.NONE);
    }

    /**
     * Zapisuje nazwy ze słownika. Nieznany składnik to błąd, bo takiego wykluczenia nie dałoby się wyegzekwować.
     * Bez zgody na alergeny znikają też ostrzeżenia o nich z ulubionych planów.
     */
    @Transactional
    Preferences save(long userId, Preferences preferences) {
        preferencesRepository.save(userId, new Preferences(
                preferences.people(),
                preferences.energyKcal(),
                preferences.diet(),
                preferences.withoutGroups(),
                preferences.withoutIngredients().stream()
                        .map(name -> ingredientService.getByNameOrAlias(name).name())
                        .collect(Collectors.toSet()),
                preferences.withoutAllergens(),
                preferences.allergenConsent()));
        if (!preferences.allergenConsent()) {
            savedPlanService.removeAllergenWarnings(userId);
        }
        return find(userId);
    }
}
