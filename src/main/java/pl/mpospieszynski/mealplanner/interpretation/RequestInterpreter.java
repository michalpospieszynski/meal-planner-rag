package pl.mpospieszynski.mealplanner.interpretation;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import pl.mpospieszynski.mealplanner.catalog.Allergen;
import pl.mpospieszynski.mealplanner.catalog.Diet;
import pl.mpospieszynski.mealplanner.catalog.FoodGroup;
import pl.mpospieszynski.mealplanner.catalog.IngredientService;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.interpretation.Interpretation.PlanInput;
import pl.mpospieszynski.mealplanner.interpretation.Interpretation.Question;
import pl.mpospieszynski.mealplanner.interpretation.Interpretation.Target;
import pl.mpospieszynski.mealplanner.interpretation.Interpretation.Topic;
import pl.mpospieszynski.mealplanner.interpretation.RequestReader.Reading;
import pl.mpospieszynski.mealplanner.preferences.Preferences;
import pl.mpospieszynski.mealplanner.text.PolishWords;

/**
 * Model tylko przepisuje, co użytkownik wykluczył. Na alergeny, grupy i składniki zamienia to kod, a gdy nie wie jak
 * albo gdy model coś pominął, pyta użytkownika. Zapisane preferencje dodaje kod, więc model ich nie widzi.
 */
@Service
class RequestInterpreter {

    static final int MAX_DAYS = 7;
    static final int MAX_PEOPLE = 20;

    /** Wyszukiwanie wymaga tekstu, a użytkownik nie zawsze mówi, na co ma ochotę. */
    static final String DEFAULT_QUERY = "domowe jedzenie";

    /** Model czasem wpisuje to zamiast pustego tekstu. */
    private static final String NO_QUERY = "brak";

    /** Słowa, które model czasem przepisuje razem z wykluczeniem. */
    private static final Set<String> NEGATIONS = Set.of("bez", "nie", "zadnych", "zadnego", "zadnej", "zaden");

    private final RequestReader requestReader;
    private final IngredientService ingredientService;

    RequestInterpreter(RequestReader requestReader, IngredientService ingredientService) {
        this.requestReader = requestReader;
        this.ingredientService = ingredientService;
    }

    /**
     * Preferencje tylko dodają wykluczenia. Liczba osób i kalorie podane w prośbie są ważniejsze od zapisanych.
     * Przy innej liczbie osób niż zapisana nie wiadomo, kogo dotyczą zapisane kalorie, więc ich nie używamy.
     */
    Interpretation interpret(String text, Preferences preferences) {
        Reading reading = requestReader.read(text);
        List<Question> questions = new ArrayList<>();
        Integer days = inRange(reading.days(), MAX_DAYS);
        if (days == null) {
            questions.add(new Question(Topic.DAYS, "Na ile dni ma być plan? Od 1 do " + MAX_DAYS + "."));
        }
        Integer requestedPeople = inRange(reading.people(), MAX_PEOPLE);
        Integer people = requestedPeople == null ? preferences.people() : requestedPeople;
        if (people == null) {
            questions.add(new Question(Topic.PEOPLE, "Dla ilu osób ma być plan? Od 1 do " + MAX_PEOPLE + "."));
        }

        RequestedMeals meals = RequestedMeals.read(text, reading.meals());
        if (meals.unclear()) {
            questions.add(new Question(Topic.MEALS, "Które posiłki mają być w planie? Najwyżej "
                    + MealType.values().length + " dziennie."));
        }
        EnergyTargets targets = EnergyTargets.read(text, people);
        if (targets.unclear()) {
            questions.add(new Question(Topic.TARGETS, "Ile kcal dziennie ma jeść każda osoba? Wpisz od "
                    + EnergyTargets.MIN + " do " + EnergyTargets.MAX + " albo zostaw puste."));
        }

        boolean savedTargets = targets.perPerson().isEmpty() && !targets.unclear()
                && !preferences.energyKcal().isEmpty() && Objects.equals(people, preferences.people());
        List<Integer> energyKcal = savedTargets ? preferences.energyKcal() : targets.perPerson();

        List<String> textStems = PolishWords.stems(text);
        Exclusions exclusions = new Exclusions();
        for (String phrase : separate(reading.exclusions())) {
            resolve(phrase, textStems, exclusions, questions);
        }
        Diet diet = stricter(reading.diet(), preferences.diet());
        boolean addedExclusions = exclusions.addAll(preferences);
        askAboutDiet(text, diet, questions);
        askAboutMissed(textStems, reading.query(), diet, exclusions, questions);

        return new Interpretation(
                new PlanInput(
                        reading.query().isBlank() || reading.query().strip().equalsIgnoreCase(NO_QUERY)
                                ? DEFAULT_QUERY
                                : reading.query(),
                        days,
                        people,
                        meals.meals(),
                        reading.maxTimeMinutes() != null && reading.maxTimeMinutes() > 0 ? reading.maxTimeMinutes() : null,
                        diet,
                        exclusions.allergens,
                        exclusions.groups,
                        exclusions.ingredients,
                        energyKcal.stream().map(energy -> energy == null ? null : new Target(energy)).toList()),
                questions,
                addedExclusions || savedTargets || diet != reading.diet() || !Objects.equals(people, requestedPeople));
    }

    /** Dieta z większą liczbą wykluczonych grup. */
    private static Diet stricter(Diet requested, Diet saved) {
        if (requested == null || saved == null) {
            return requested == null ? saved : requested;
        }
        return saved.excludedGroups().containsAll(requested.excludedGroups()) ? saved : requested;
    }

    private static final class Exclusions {
        private final Set<Allergen> allergens = EnumSet.noneOf(Allergen.class);
        private final Set<FoodGroup> groups = EnumSet.noneOf(FoodGroup.class);
        private final Set<String> ingredients = new TreeSet<>();

        /** Zwraca {@code true}, gdy w prośbie czegoś z preferencji nie było. */
        boolean addAll(Preferences preferences) {
            return allergens.addAll(preferences.withoutAllergens())
                    | groups.addAll(preferences.withoutGroups())
                    | ingredients.addAll(preferences.withoutIngredients());
        }
    }

    private static Integer inRange(Integer number, int max) {
        return number != null && number >= 1 && number <= max ? number : null;
    }

    /** Rozdziela "soja i gluten" i pomija przeczenia. */
    private static List<String> separate(List<String> exclusions) {
        return exclusions.stream()
                .flatMap(exclusion -> List.of(exclusion.split("(?iU),|\\b(?:i|ani|oraz|lub|albo)\\b")).stream())
                .map(part -> List.of(part.strip().split("\\s+")).stream()
                        .filter(word -> PolishWords.split(word).stream().noneMatch(NEGATIONS::contains))
                        .collect(Collectors.joining(" ")))
                .filter(part -> !PolishWords.split(part).isEmpty())
                .distinct()
                .toList();
    }

    private void resolve(String phrase, List<String> textStems, Exclusions exclusions, List<Question> questions) {
        List<String> stems = PolishWords.stems(phrase);
        List<FoodTerm> terms = FoodTerm.findIn(stems);
        boolean wholePhrase = terms.size() == 1 && terms.getFirst().stems().size() == stems.size();
        // "mleko kokosowe" to składnik, a nie mleko, dlatego baza ma pierwszeństwo przed częścią nazwy.
        Set<String> ingredients = wholePhrase ? Set.of() : findIngredients(stems);
        if (ingredients.isEmpty() && terms.isEmpty()) {
            questions.add(new Question(Topic.EXCLUSIONS, "Nie znam składnika „" + phrase
                    + "”, więc go nie wykluczam. Czy możesz nazwać go inaczej?"));
            return;
        }
        List<FoodTerm> termsInText = FoodTerm.findIn(textStems);
        boolean inText = ingredients.isEmpty()
                ? terms.stream().allMatch(term -> termsInText.stream().anyMatch(term::sameMeaning))
                : textStems.containsAll(stems);
        if (!inText) {
            questions.add(new Question(Topic.EXCLUSIONS, "Czy wykluczyć „" + phrase + "”? Nie widzę tego w prośbie."));
            return;
        }
        if (ingredients.isEmpty()) {
            terms.forEach(term -> {
                exclusions.allergens.addAll(term.allergens());
                exclusions.groups.addAll(term.groups());
            });
        }
        exclusions.ingredients.addAll(ingredients);
    }

    /** Najpierw szuka dokładnej nazwy, a potem nazw z tymi słowami, np. "kurczak" to też "pierś z kurczaka". */
    private Set<String> findIngredients(List<String> stems) {
        Map<String, String> names = ingredientService.findNamesByNameOrAlias();
        Set<String> wanted = Set.copyOf(stems);
        Set<String> exact = new TreeSet<>();
        Set<String> containing = new TreeSet<>();
        names.forEach((nameOrAlias, name) -> {
            Set<String> nameStems = new HashSet<>(PolishWords.stems(nameOrAlias));
            if (nameStems.equals(wanted)) {
                exact.add(name);
            } else if (nameStems.containsAll(wanted)) {
                containing.add(name);
            }
        });
        return exact.isEmpty() ? containing : exact;
    }

    private static void askAboutDiet(String text, Diet diet, List<Question> questions) {
        List<String> words = PolishWords.split(text);
        boolean vegan = words.stream().anyMatch(word -> word.startsWith("wega") || word.startsWith("roslinn"));
        boolean vegetarian = words.stream().anyMatch(word -> word.startsWith("wegetaria"));
        if (vegan && diet != Diet.VEGAN) {
            questions.add(new Question(Topic.DIET, "Czy plan ma być wegański?"));
        } else if (vegetarian && diet == null) {
            questions.add(new Question(Topic.DIET, "Czy plan ma być wegetariański?"));
        }
    }

    /** Zabezpieczenie przed pominięciem alergenu przez model: pyta o każdy, który jest w prośbie, a nie w odczycie. */
    private static void askAboutMissed(
            List<String> textStems, String query, Diet diet, Exclusions exclusions, List<Question> questions) {
        List<String> queryStems = PolishWords.stems(query);
        boolean queryExcludes = PolishWords.split(query).stream().anyMatch(NEGATIONS::contains);
        List<FoodTerm> wanted = queryExcludes ? List.of() : FoodTerm.findIn(queryStems);
        FoodTerm.findIn(textStems).stream()
                .filter(term -> !isExcluded(term, diet, exclusions))
                .filter(term -> !wanted.contains(term))
                .map(term -> new Question(Topic.EXCLUSIONS, "Czy wykluczyć „" + term.name()
                        + "”? Jest o tym mowa w prośbie."))
                .distinct()
                .forEach(questions::add);
    }

    private static boolean isExcluded(FoodTerm term, Diet diet, Exclusions exclusions) {
        Set<FoodGroup> groups = EnumSet.copyOf(exclusions.groups);
        if (diet != null) {
            groups.addAll(diet.excludedGroups());
        }
        return term.groups().isEmpty()
                ? exclusions.allergens.containsAll(term.allergens())
                : groups.containsAll(term.groups());
    }
}
