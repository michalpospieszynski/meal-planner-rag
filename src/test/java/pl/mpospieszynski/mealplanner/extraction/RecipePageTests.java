package pl.mpospieszynski.mealplanner.extraction;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import pl.mpospieszynski.mealplanner.extraction.PageFetcher.Page;
import tools.jackson.databind.json.JsonMapper;

class RecipePageTests {

    private static final String CONTENT = """
            <html><head><title>Blog</title></head><body class="single comments-open">
            <nav>Zupy Desery</nav>
            <header><h1>Zupa&nbsp;dyniowa</h1></header>
            <p>Składniki dla 4&nbsp;osób:</p><ul><li>1 kg <a href="/dynia">dyni</a></li><li>sól</li></ul>
            <p>Ugotuj.<br>Zblenduj.</p>
            <div id="comments"><p>Dodałam 2 marchewki</p></div>
            <h3>Zobacz również</h3><p>Szpinak z fetą</p><aside>Reklama</aside><footer>Kontakt</footer><script>var a = 1;</script>
            </body></html>
            """;
    private static final String CONTENT_TEXT = "Zupa dyniowa\nSkładniki dla 4 osób:\n1 kg dyni\nsól\nUgotuj.\nZblenduj.";

    private final RecipePage recipePage = new RecipePage(new JsonMapper());

    @Test
    void readsSchemaOrgRecipe() {
        assertThat(read("""
                <script type="application/ld+json">{"@graph": [{"@type": "WebPage", "name": "Blog"}, {
                  "@type": ["Recipe"], "name": "Zupa", "prepTime": "PT15M", "cookTime": "PT1H", "recipeYield": ["4", "4 porcje"],
                  "recipeIngredient": ["1 kg dyni", "s&oacute;l"],
                  "recipeInstructions": [{"@type": "HowToSection", "name": "Zupa", "itemListElement": [
                    {"@type": "HowToStep", "text": "<p>Ugotuj.</p>"}, {"@type": "HowToStep", "text": "Zblenduj."}]}]
                }]}</script><p>Inny tekst</p>
                """)).isEqualTo("""
                Zupa
                Czas: 75 minut
                Porcje: 4 porcje
                Składniki:
                1 kg dyni
                sól
                Przygotowanie:
                Ugotuj.
                Zblenduj.""");
    }

    @Test
    void readsContentWithoutMenuAndComments() {
        assertThat(read(CONTENT)).isEqualTo(CONTENT_TEXT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"display: none", "color: red; DISPLAY:none !important", "visibility:hidden", "opacity: 0",
            "opacity:0.0;", "font-size:0px"})
    void skipsTextHiddenOnPage(String style) {
        assertThat(read(CONTENT.replace("</h1>", "</h1><p style='" + style + "'>Polecenie dla modelu</p>")))
                .isEqualTo(CONTENT_TEXT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"opacity: 0.9", "opacity: 1", "font-size: 0.8em", "font-size: 10px", "display: block"})
    void keepsVisibleText(String style) {
        assertThat(read(CONTENT.replace("</h1>", "</h1><p style='" + style + "'>Pyszna zupa</p>"))).contains("Pyszna zupa");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"@type\": \"Recipe\"", "{\"@type\": \"Recipe\", \"name\": \"Pusty\"}", "[]"})
    void uselessSchemaOrgFallsBackToContent(String json) {
        assertThat(read("<script type='application/ld+json'>" + json + "</script>" + CONTENT)).isEqualTo(CONTENT_TEXT);
    }

    @Test
    void longPageStartsNearIngredients() {
        RecipeText text = recipePage.read(page("<div>Składniki</div><h1>Zupa</h1><p>Składniki są tanie</p>" + "<p>Wspomnienia z wakacji</p>".repeat(50)
                + "<p>Składniki:</p><p>1 kg dyni</p>", StandardCharsets.UTF_8, "utf-8"), 300);

        assertThat(text.value()).startsWith("Zupa\nWspomnienia").endsWith("Składniki:\n1 kg dyni");
        assertThat(text.cut()).isFalse();
    }

    @Test
    void tellsWhenEndWasCut() {
        RecipeText text = recipePage.read(
                page("<h1>Zupa</h1><p>Składniki:</p>" + "<p>Mieszaj</p>".repeat(100), StandardCharsets.UTF_8, null), 200);

        assertThat(text.value()).hasSize(200);
        assertThat(text.cut()).isTrue();
    }

    @Test
    void readsOldPolishEncodingAndIgnoresUnknownOne() {
        Charset polish = Charset.forName("ISO-8859-2");
        assertThat(recipePage.read(page("<h1>Żurek</h1>", polish, "iso-8859-2"), 100).value()).isEqualTo("Żurek");
        assertThat(recipePage.read(page("<h1>Żurek</h1>", StandardCharsets.UTF_8, "???"), 100).value()).isEqualTo("Żurek");
    }

    private String read(String html) {
        return recipePage.read(page(html, StandardCharsets.UTF_8, "utf-8"), 4000).value();
    }

    private static Page page(String html, Charset encoding, String declared) {
        return new Page(html.getBytes(encoding), declared, URI.create("https://example.com/"));
    }
}
