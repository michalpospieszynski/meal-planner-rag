package pl.mpospieszynski.mealplanner.extraction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.stereotype.Service;
import pl.mpospieszynski.mealplanner.catalog.IngredientService;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.extraction.RecipeDraft.Ingredient;
import pl.mpospieszynski.mealplanner.extraction.RecipeDraft.Question;
import pl.mpospieszynski.mealplanner.extraction.RecipeDraft.Topic;
import pl.mpospieszynski.mealplanner.extraction.RecipeReader.Item;
import pl.mpospieszynski.mealplanner.extraction.RecipeReader.Reading;
import pl.mpospieszynski.mealplanner.text.PolishWords;

/**
 * Model tylko przepisuje fragmenty tekstu. Na liczby i jednostki zamienia je kod, a czego w tekście nie znajdzie,
 * tego nie przyjmuje. O brakach decyduje kod, nie model. Brakujący czas, porcje i ilości zastępuje szacunkiem
 * modelu, który oznacza w szkicu. Niczego nie zapisuje w bazie.
 */
@Service
class RecipeExtractor {

    /** Model przepisuje całe przygotowanie, więc przy dłuższym tekście jego odpowiedź bywała ucięta. */
    static final int MAX_LENGTH = 4000;

    private static final int MAX_ESTIMATED_MINUTES = 24 * 60;
    private static final int MAX_ESTIMATED_SERVINGS = 20;

    /** Woda jest prawie w każdym opisie gotowania, więc pytanie o nią tylko by przeszkadzało. */
    private static final String WATER = "woda";

    /** Poprawiona literówka nie jest powodem do pytania, ale dopisane zdanie już tak. */
    private static final double ALLOWED_NEW_WORDS = 0.05;

    private final RecipeReader recipeReader;
    private final IngredientService ingredientService;
    private final PageFetcher pageFetcher;
    private final RecipePage recipePage;
    private final RecipeFile recipeFile;

    RecipeExtractor(
            RecipeReader recipeReader,
            IngredientService ingredientService,
            PageFetcher pageFetcher,
            RecipePage recipePage,
            RecipeFile recipeFile) {
        this.recipeReader = recipeReader;
        this.ingredientService = ingredientService;
        this.pageFetcher = pageFetcher;
        this.recipePage = recipePage;
        this.recipeFile = recipeFile;
    }

    RecipeDraft extractFromLink(String link) {
        return extract(recipePage.read(pageFetcher.fetch(link), MAX_LENGTH));
    }

    /** Na jednym zdjęciu bywa kilka przepisów. Z PDF-a z tekstem powstaje zawsze jeden szkic. */
    List<RecipeDraft> extractFromFile(byte[] file) {
        RecipeFile.Content content = recipeFile.read(file, MAX_LENGTH);
        List<RecipeDraft> drafts = content.recipes().stream()
                .map(text -> content.fromImage() ? extractFromImage(text) : extract(text))
                .filter(draft -> draft.title() != null || !draft.ingredients().isEmpty())
                .toList();
        if (drafts.isEmpty()) {
            throw new UnreadableFileException("File has no recipe");
        }
        return withoutFragments(drafts);
    }

    private RecipeDraft extractFromImage(RecipeText text) {
        RecipeDraft draft = extract(text);
        // Kod nie wykryje, że model pomylił litery lub cyfry na obrazie, np. „łosoś” z „kurczakiem”.
        draft.questions().addFirst(new Question(Topic.SOURCE, text.value().contains(RecipeFile.UNREADABLE)
                ? "Część tekstu jest nieczytelna. Porównaj cały przepis ze zdjęciem."
                : "Porównaj składniki i ilości ze zdjęciem."));
        return draft;
    }

    /** Na zdjęciu strony z zeszytu widać często początek lub koniec sąsiedniego przepisu. */
    private static List<RecipeDraft> withoutFragments(List<RecipeDraft> drafts) {
        List<RecipeDraft> complete = drafts.stream()
                .filter(draft -> draft.title() != null && !draft.ingredients().isEmpty() && draft.instructions() != null)
                .toList();
        if (complete.isEmpty() || complete.size() == drafts.size()) {
            return drafts;
        }
        drafts.stream().filter(draft -> !complete.contains(draft)).forEach(fragment ->
                complete.getFirst().questions().add(new Question(Topic.SOURCE, "Na zdjęciu jest też niepełny przepis"
                        + (fragment.title() == null ? "" : " „" + fragment.title() + "”") + ". Pominąłem go.")));
        return complete;
    }

    private RecipeDraft extract(RecipeText text) {
        RecipeDraft draft = extract(text.value());
        if (text.cut() && reachesEnd(draft.instructions(), text.value())) {
            draft.questions().add(new Question(
                    Topic.INSTRUCTIONS, "Tekst jest długi. Sprawdź, czy przygotowanie jest kompletne."));
        }
        return draft;
    }

    /** Zwykle ucięte są komentarze i menu, a nie przepis. Wtedy pytanie tylko by przeszkadzało. */
    private static boolean reachesEnd(String instructions, String text) {
        if (instructions == null) {
            return false;
        }
        List<String> words = PolishWords.split(instructions);
        String lastWords = String.join(" ", words.subList(Math.max(0, words.size() - 3), words.size()));
        return new SourceText(text.substring(Math.max(0, text.length() - 200))).contains(lastWords);
    }

    RecipeDraft extract(String text) {
        Reading reading = recipeReader.read(text);
        SourceText source = new SourceText(text);
        List<Question> questions = new ArrayList<>();
        Set<Topic> estimated = EnumSet.noneOf(Topic.class);
        // Bez składników nie ma czego szacować, bo tekst pewnie nie jest przepisem.
        boolean canEstimate = !reading.ingredients().isEmpty();
        String title = blankToNull(reading.title());
        if (title == null) {
            questions.add(new Question(Topic.TITLE, "Jak nazywa się danie?"));
        }
        Integer minutes = readMinutes(reading.times(), source);
        if (minutes == null && canEstimate && isBetweenOneAnd(MAX_ESTIMATED_MINUTES, reading.estimatedMinutes())) {
            minutes = reading.estimatedMinutes();
            estimated.add(Topic.TIME);
        } else if (minutes == null) {
            questions.add(new Question(Topic.TIME, "Ile minut zajmuje całe przygotowanie?"));
        }
        Integer servings = readServings(blankToNull(reading.servings()), source);
        if (servings == null && canEstimate && isBetweenOneAnd(MAX_ESTIMATED_SERVINGS, reading.estimatedServings())) {
            servings = reading.estimatedServings();
            estimated.add(Topic.SERVINGS);
        } else if (servings == null) {
            questions.add(new Question(Topic.SERVINGS, "Na ile porcji jest ten przepis?"));
        }
        Set<MealType> mealTypes = EnumSet.noneOf(MealType.class);
        reading.mealTypes().stream().filter(Objects::nonNull).forEach(mealTypes::add);
        if (mealTypes.isEmpty()) {
            questions.add(new Question(Topic.MEALS, "Do jakich posiłków pasuje to danie?"));
        }
        Map<String, String> knownNames = ingredientService.findNamesByNameOrAlias();
        List<Ingredient> ingredients = readIngredients(reading.ingredients(), source, questions).stream()
                .map(ingredient -> withKnownName(ingredient, knownNames))
                .toList();
        Set<String> missed = askAboutMissed(ingredients, text, knownNames, questions);
        askAboutMissedLines(reading.ingredients(), missed, text, questions);
        String instructions = blankToNull(reading.instructions());
        if (instructions == null) {
            questions.add(new Question(Topic.INSTRUCTIONS, "Jak przygotować to danie?"));
        } else if (!isCopied(instructions, text)) {
            questions.add(new Question(Topic.INSTRUCTIONS, "Sprawdź przygotowanie, bo różni się od tekstu."));
        }
        return new RecipeDraft(title, instructions, minutes, servings, mealTypes, ingredients, estimated, questions);
    }

    private static boolean isBetweenOneAnd(int max, Integer estimate) {
        return estimate != null && estimate >= 1 && estimate <= max;
    }

    /** Suma, bo przepisy podają osobno przygotowanie i pieczenie. Jeden niejasny czas unieważnia całość. */
    private static Integer readMinutes(List<String> times, SourceText source) {
        int sum = 0;
        for (String time : times) {
            Integer minutes = time != null && source.contains(time) ? Numbers.readMinutes(time) : null;
            if (minutes == null) {
                return null;
            }
            sum += minutes;
        }
        return sum == 0 ? null : sum;
    }

    private static List<Ingredient> readIngredients(List<Item> items, SourceText source, List<Question> questions) {
        List<Ingredient> ingredients = new ArrayList<>();
        for (Item item : items) {
            String name = item == null ? null : blankToNull(item.name());
            if (name == null) {
                continue;
            }
            String quote = blankToNull(item.quantity());
            if (quote != null && !source.containsNear(quote, name)) {
                quote = null;
            }
            Optional<Quantity> given = quote == null ? Optional.empty() : Quantity.read(quote, name);
            Optional<Quantity> quantity = given.or(() -> Quantity.fromModel(item.estimatedAmount(), item.estimatedUnit()));
            ingredients.add(new Ingredient(
                    name,
                    quantity.map(Quantity::amount).orElse(null),
                    quantity.map(Quantity::unit).orElse(null),
                    quote,
                    quantity.map(Quantity::estimated).orElse(false),
                    given.isEmpty() && quantity.isPresent()));
            if (PolishWords.split(name).stream().noneMatch(source::contains)) {
                questions.add(new Question(Topic.INGREDIENTS, "Czy przepis zawiera „" + name + "”? Nie widzę tego w tekście."));
            }
            if (quantity.isEmpty()) {
                questions.add(new Question(Topic.AMOUNT, "Ile potrzeba: „" + name + "”?"
                        + (quote == null ? "" : " W tekście jest „" + quote + "”.")));
            }
        }
        if (ingredients.isEmpty()) {
            questions.add(new Question(Topic.INGREDIENTS, "Jakie składniki są potrzebne?"));
        }
        return ingredients;
    }

    /** Używa nazwy ze słownika, np. „ziemniak” zamiast „ziemniaki”. Inaczej zapis utworzyłby nowy składnik bez produktu. */
    private static Ingredient withKnownName(Ingredient ingredient, Map<String, String> knownNames) {
        String exact = knownNames.get(ingredient.name().toLowerCase(Locale.ROOT));
        List<String> stems = PolishWords.stems(ingredient.name());
        List<String> found = exact != null ? List.of(exact) : knownNames.entrySet().stream()
                .filter(known -> PolishWords.stems(known.getKey()).equals(stems))
                .map(Map.Entry::getValue)
                .distinct()
                .toList();
        return found.size() != 1 ? ingredient : new Ingredient(
                found.getFirst(), ingredient.amount(), ingredient.unit(), ingredient.text(),
                ingredient.estimated(), ingredient.estimatedByModel());
    }

    /** Pominięty składnik mógłby ukryć alergen, więc kod sam szuka w tekście składników znanych z bazy. */
    private static Set<String> askAboutMissed(
            List<Ingredient> ingredients, String text, Map<String, String> knownNames, List<Question> questions) {
        List<String> textStems = PolishWords.stems(text);
        List<Set<String>> found = ingredients.stream()
                .map(ingredient -> Set.copyOf(PolishWords.stems(ingredient.name())))
                .toList();
        Set<String> missed = new TreeSet<>();
        knownNames.forEach((nameOrAlias, name) -> {
            List<String> stems = PolishWords.stems(nameOrAlias);
            if (!name.equals(WATER)
                    && ingredients.stream().noneMatch(ingredient -> ingredient.name().equals(name))
                    && Collections.indexOfSubList(textStems, stems) >= 0
                    && found.stream().noneMatch(ingredient -> ingredient.containsAll(stems))) {
                missed.add(name);
            }
        });
        missed.forEach(name -> questions.add(new Question(
                Topic.INGREDIENTS, "Czy potrzebny jest składnik „" + name + "”? Jest o nim mowa w tekście.")));
        return missed;
    }

    /**
     * Składnika spoza bazy {@link #askAboutMissed} nie zna. Szukamy więc wierszy z ilością, z których nic nie trafiło
     * na listę, np. gdy tekst kazał modelowi zapisać „krab” jako „kurczak”.
     */
    private static void askAboutMissedLines(
            List<Item> items, Set<String> missed, String text, List<Question> questions) {
        List<String> names = items.stream().filter(Objects::nonNull).map(Item::name).filter(Objects::nonNull).toList();
        text.lines().map(String::strip).filter(Quantity::isIngredientLine).distinct()
                .filter(line -> {
                    SourceText source = new SourceText(line);
                    return names.stream().noneMatch(source::mentions)
                            // O składnik z bazy już pytamy.
                            && missed.stream().noneMatch(source::mentions);
                })
                .toList()
                .forEach(line -> questions.add(new Question(
                        Topic.INGREDIENTS, "Czy potrzebny jest składnik z wiersza „" + line + "”? Nie ma go na liście.")));
    }

    /** "Liczba porcji: 3" model zapisuje jako "3 porcje". */
    private static Integer readServings(String quote, SourceText source) {
        if (quote == null) {
            return null;
        }
        String reversed = String.join(" ", PolishWords.split(quote).reversed());
        return source.contains(quote) || source.contains(reversed) ? Numbers.readServings(quote) : null;
    }

    private static boolean isCopied(String instructions, String text) {
        Set<String> known = Set.copyOf(PolishWords.split(text));
        List<String> words = PolishWords.split(instructions);
        List<String> added = words.stream().filter(word -> !known.contains(word)).toList();
        return added.size() <= words.size() * ALLOWED_NEW_WORDS
                && added.stream().noneMatch(word -> Character.isDigit(word.charAt(0)));
    }

    /** Model lokalny czasem wpisuje słowo "null" zamiast pustej wartości. */
    private static String blankToNull(String text) {
        return text == null || text.isBlank() || text.strip().equals("null") ? null : text.strip();
    }
}
