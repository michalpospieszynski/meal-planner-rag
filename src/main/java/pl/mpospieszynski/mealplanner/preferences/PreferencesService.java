package pl.mpospieszynski.mealplanner.preferences;

import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import pl.mpospieszynski.mealplanner.catalog.IngredientService;

@Service
public class PreferencesService {

    private final PreferencesRepository preferencesRepository;
    private final IngredientService ingredientService;

    PreferencesService(PreferencesRepository preferencesRepository, IngredientService ingredientService) {
        this.preferencesRepository = preferencesRepository;
        this.ingredientService = ingredientService;
    }

    public Preferences find(long userId) {
        return preferencesRepository.find(userId).orElse(Preferences.NONE);
    }

    /** Zapisuje nazwy ze słownika. Nieznany składnik to błąd, bo takiego wykluczenia nie dałoby się wyegzekwować. */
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
        return find(userId);
    }
}
