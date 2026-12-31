package pl.mpospieszynski.mealplanner.interpretation;

import static pl.mpospieszynski.mealplanner.catalog.Allergen.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import pl.mpospieszynski.mealplanner.catalog.Allergen;
import pl.mpospieszynski.mealplanner.catalog.FoodGroup;
import pl.mpospieszynski.mealplanner.text.PolishWords;

/** Słowo, które oznacza cały alergen albo grupę, a nie pojedynczy składnik. {@code name} pokazujemy w pytaniach. */
record FoodTerm(String name, List<String> stems, Set<Allergen> allergens, Set<FoodGroup> groups) {

    /** Od najdłuższych, żeby "orzeszki ziemne" nie były zwykłymi orzechami. */
    private static final List<FoodTerm> TERMS = Stream.of(
                    terms(Set.of(GLUTEN), Set.of(), "gluten", "bezglutenowe", "celiakia", "pszenica"),
                    terms(Set.of(CRUSTACEANS), Set.of(), "skorupiaki"),
                    terms(Set.of(EGGS), Set.of(FoodGroup.EGGS), "jajka", "jaja"),
                    terms(Set.of(FISH), Set.of(FoodGroup.FISH), "ryby"),
                    terms(Set.of(PEANUTS), Set.of(),
                            "orzeszki ziemne", "orzechy ziemne", "orzeszki arachidowe", "orzechy arachidowe", "fistaszki"),
                    terms(Set.of(SOYBEANS), Set.of(), "soja", "soi"),
                    terms(Set.of(MILK), Set.of(), "mleko", "laktoza"),
                    terms(Set.of(MILK), Set.of(FoodGroup.DAIRY), "nabiał"),
                    terms(Set.of(NUTS), Set.of(), "orzechy"),
                    terms(Set.of(CELERY), Set.of(), "seler", "selerze"),
                    terms(Set.of(MUSTARD), Set.of(), "gorczyca"),
                    terms(Set.of(SESAME), Set.of(), "sezam"),
                    terms(Set.of(SULPHITES), Set.of(), "siarczyny"),
                    terms(Set.of(LUPIN), Set.of(), "łubin"),
                    terms(Set.of(MOLLUSCS), Set.of(), "mięczaki", "małże"),
                    terms(Set.of(CRUSTACEANS, MOLLUSCS), Set.of(FoodGroup.SEAFOOD), "owoce morza"),
                    terms(Set.of(), Set.of(FoodGroup.MEAT), "mięso"),
                    terms(Set.of(), Set.of(FoodGroup.CHEESE), "ser"),
                    terms(Set.of(), Set.of(FoodGroup.HONEY), "miód"))
            .flatMap(List::stream)
            .sorted(Comparator.comparingInt((FoodTerm term) -> term.stems().size()).reversed())
            .toList();

    private static List<FoodTerm> terms(Set<Allergen> allergens, Set<FoodGroup> groups, String... names) {
        return Stream.of(names).map(name -> new FoodTerm(names[0], PolishWords.stems(name), allergens, groups)).toList();
    }

    /** Wszystkie takie słowa w tekście. Każde słowo tekstu liczy się raz. */
    static List<FoodTerm> findIn(List<String> textStems) {
        List<String> remaining = new ArrayList<>(textStems);
        List<FoodTerm> found = new ArrayList<>();
        for (FoodTerm term : TERMS) {
            int start = Collections.indexOfSubList(remaining, term.stems());
            while (start >= 0) {
                if (!found.contains(term)) {
                    found.add(term);
                }
                Collections.fill(remaining.subList(start, start + term.stems().size()), "");
                start = Collections.indexOfSubList(remaining, term.stems());
            }
        }
        return found;
    }

    boolean sameMeaning(FoodTerm other) {
        return allergens.equals(other.allergens) && groups.equals(other.groups);
    }
}
