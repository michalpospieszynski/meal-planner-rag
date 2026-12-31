package pl.mpospieszynski.mealplanner.extraction;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.time.DateTimeException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.NodeVisitor;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.extraction.PageFetcher.Page;
import pl.mpospieszynski.mealplanner.extraction.PageFetcher.PageUnavailableException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Wyjmuje ze strony tekst przepisu. Najpierw z danych schema.org/Recipe, które wiele stron podaje dla wyszukiwarek,
 * a gdy ich nie ma, z treści strony. W obu przypadkach dalej czyta go ten sam model.
 */
@Component
class RecipePage {

    private static final String NOT_CONTENT = "script, style, noscript, template, svg, iframe, nav, header:not(:has(h1)),"
            + " footer, aside, form, button, [hidden], [id*=comment], [class*=comment],"
            // Tego nie widać na stronie, więc mogłoby być poleceniem dla modelu. Ukrycia przez klasę CSS stąd nie widać.
            + " [style~=(?i)(display\\s*:\\s*none|visibility\\s*:\\s*hidden|(opacity|font-size)\\s*:\\s*0*\\.?0+(px|r?em|%)?\\s*(!|;|$))]";

    private final JsonMapper jsonMapper;

    RecipePage(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    RecipeText read(Page page, int maxLength) {
        Document document = parse(page);
        return findRecipe(document).map(recipe -> RecipeText.of(describe(recipe), maxLength))
                .orElseGet(() -> RecipeText.of(readContent(document), maxLength));
    }

    private static Document parse(Page page) {
        String charset = page.charset() != null && isSupported(page.charset()) ? page.charset() : null;
        try {
            return Jsoup.parse(new ByteArrayInputStream(page.html()), charset, page.address().toString());
        } catch (IOException exception) {
            throw new PageUnavailableException("Page cannot be parsed", exception);
        }
    }

    private static boolean isSupported(String charset) {
        try {
            return Charset.isSupported(charset);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    /** Dane bez składników są bezużyteczne, więc wtedy czytamy treść strony. */
    private Optional<JsonNode> findRecipe(Document document) {
        for (Element script : document.select("script[type=application/ld+json]")) {
            try {
                Optional<JsonNode> recipe = findRecipe(jsonMapper.readTree(script.data()));
                if (recipe.isPresent()) {
                    return recipe;
                }
            } catch (JacksonException exception) {
                // Strony miewają błędy w tych danych. Zostaje treść strony.
            }
        }
        return Optional.empty();
    }

    private static Optional<JsonNode> findRecipe(JsonNode node) {
        if (values(node.path("@type")).contains("Recipe") && !values(node.path("recipeIngredient")).isEmpty()) {
            return Optional.of(node);
        }
        for (JsonNode child : node) {
            Optional<JsonNode> recipe = findRecipe(child);
            if (recipe.isPresent()) {
                return recipe;
            }
        }
        return Optional.empty();
    }

    /** Zapisuje dane tak, jak wyglądałyby na stronie, więc dalsza droga jest jedna. */
    private static String describe(JsonNode recipe) {
        List<String> lines = new ArrayList<>(values(recipe.path("name")));
        totalMinutes(recipe).ifPresent(minutes -> lines.add("Czas: " + minutes + " minut"));
        // Strony podają porcje podwójnie, np. ["4", "4 porcje"].
        values(recipe.path("recipeYield")).stream().reduce((first, last) -> last)
                .ifPresent(servings -> lines.add("Porcje: " + servings));
        lines.add("Składniki:");
        lines.addAll(values(recipe.path("recipeIngredient")));
        lines.add("Przygotowanie:");
        lines.addAll(values(recipe.path("recipeInstructions")));
        return String.join("\n", lines);
    }

    private static Optional<Long> totalMinutes(JsonNode recipe) {
        long total = minutes(recipe.path("totalTime"));
        long sum = total > 0 ? total : minutes(recipe.path("prepTime")) + minutes(recipe.path("cookTime"));
        return sum > 0 ? Optional.of(sum) : Optional.empty();
    }

    private static long minutes(JsonNode time) {
        try {
            return time.isString() ? Duration.parse(time.asString().strip()).toMinutes() : 0;
        } catch (DateTimeException exception) {
            return 0;
        }
    }

    /** Teksty z wartości, listy albo kroków ({@code HowToStep}), także pogrupowanych. Usuwa z nich HTML. */
    private static List<String> values(JsonNode node) {
        if (node.isValueNode()) {
            String text = node.isNull() ? "" : Jsoup.parse(node.asString()).text().strip();
            return text.isEmpty() ? List.of() : List.of(text);
        }
        if (node.isObject()) {
            return values(node.has("itemListElement") ? node.path("itemListElement")
                    : node.has("text") ? node.path("text") : node.path("name"));
        }
        List<String> values = new ArrayList<>();
        node.forEach(child -> values.addAll(values(child)));
        return values;
    }

    private static List<String> readContent(Document document) {
        String title = Optional.ofNullable(document.selectFirst("h1")).map(Element::text).filter(text -> !text.isBlank())
                .orElseGet(document::title);
        // Klasy strony opisują całą stronę, więc nie mogą decydować o jej usunięciu.
        document.body().select(NOT_CONTENT).stream()
                .filter(element -> element != document.body() && element.selectFirst("h1") == null)
                .forEach(Element::remove);
        List<String> lines = new ArrayList<>(readLines(document.body()));
        // Przed tytułem jest menu strony, jeśli zostało.
        List<String> recipe = new ArrayList<>(lines.subList(lines.indexOf(title) + 1, lines.size()));
        recipe.addFirst(title);
        return recipe;
    }

    private static List<String> readLines(Element body) {
        StringBuilder text = new StringBuilder();
        body.traverse(new NodeVisitor() {
            @Override
            public void head(Node node, int depth) {
                if (node instanceof TextNode textNode) {
                    text.append(textNode.getWholeText().replaceAll("\\s+", " "));
                } else if (breaksLine(node)) {
                    text.append('\n');
                }
            }

            @Override
            public void tail(Node node, int depth) {
                if (breaksLine(node)) {
                    text.append('\n');
                }
            }
        });
        return text.toString().lines().map(line -> line.replace('\u00a0', ' ').strip()).filter(line -> !line.isEmpty()).toList();
    }

    private static boolean breaksLine(Node node) {
        return node instanceof Element element && (element.isBlock() || element.normalName().equals("br"));
    }
}
