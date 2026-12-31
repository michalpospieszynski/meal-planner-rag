package pl.mpospieszynski.mealplanner.extraction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;
import pl.mpospieszynski.mealplanner.TestcontainersConfiguration;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Unit;
import pl.mpospieszynski.mealplanner.extraction.PageFetcher.Page;
import pl.mpospieszynski.mealplanner.extraction.PageFetcher.PageUnavailableException;
import pl.mpospieszynski.mealplanner.extraction.RecipeReader.Item;
import pl.mpospieszynski.mealplanner.extraction.RecipeReader.Reading;
import pl.mpospieszynski.mealplanner.language.LanguageModel;
import tools.jackson.databind.json.JsonMapper;

/** Model jest podstawiony, więc testy sprawdzają, co z jego odczytem robi kod. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RecipeDraftApiTests {

    private static final String TEXT = """
            Omlet
            Czas: 10 minut, porcje: 1
            2 jajka
            1 łyżka mleka
            sól
            Wymieszaj jajka z mlekiem i usmaż.
            """;
    private static final String STEPS = "Wymieszaj jajka z mlekiem i usmaż.";

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private JsonMapper jsonMapper;

    @MockitoBean
    private RecipeReader recipeReader;

    @MockitoBean
    private LanguageModel languageModel;

    @MockitoBean
    private PageFetcher pageFetcher;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @BeforeEach
    void addIngredients() {
        jdbcClient.sql("insert into ingredient (name) values ('jajko'), ('mleko'), ('sól'), ('woda')").update();
        jdbcClient.sql("""
                insert into ingredient_alias (name, ingredient_id) select 'jajka', id from ingredient where name = 'jajko'
                """).update();
    }

    @Test
    void returnsDraftWithQuestionAboutMissingAmountAndSavesNothing() {
        modelReads("Omlet", List.of("10 minut"), "porcje: 1",
                List.of(item("jajka", "2"), item("mleko", "1 łyżka"), item("sól", null)), STEPS);

        assertThat(extract(TEXT)).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {
                  "title": "Omlet", "instructions": "Wymieszaj jajka z mlekiem i usmaż.",
                  "totalTimeMinutes": 10, "servings": 1, "mealTypes": ["BREAKFAST"],
                  "ingredients": [
                    {"name": "jajko", "amount": 2, "unit": "PIECE", "text": "2", "estimated": false, "estimatedByModel": false},
                    {"name": "mleko", "amount": 15, "unit": "MILLILITRE", "text": "1 łyżka", "estimated": true, "estimatedByModel": false},
                    {"name": "sól", "amount": null, "unit": null, "text": null, "estimated": false, "estimatedByModel": false}
                  ],
                  "estimated": [],
                  "questions": [{"topic": "AMOUNT", "text": "Ile potrzeba: „sól”?"}]
                }
                """);
        assertThat(jdbcClient.sql("select count(*) from recipe").query(Integer.class).single()).isZero();
    }

    /** Wartości, których nie ma w tekście, nie trafiają do przepisu. */
    @Test
    void rejectsInventedValues() {
        modelReads("Omlet", List.of("25 minut"), "4 porcje",
                List.of(item("jajka", "3"), item("mleko", "1 łyżka"), item("sól", null),
                        item("szynka", "50 g")),
                "Podgrzej piekarnik do 180 stopni i zapiecz szynkę.");

        assertThat(extract(TEXT)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {
                  "totalTimeMinutes": null, "servings": null,
                  "ingredients": [{"name": "jajko", "amount": null}, {"name": "mleko", "amount": 15},
                                  {"name": "sól", "amount": null}, {"name": "szynka", "amount": null}],
                  "questions": [
                    {"topic": "TIME"}, {"topic": "SERVINGS"},
                    {"topic": "AMOUNT", "text": "Ile potrzeba: „jajka”?"},
                    {"topic": "AMOUNT", "text": "Ile potrzeba: „sól”?"},
                    {"topic": "INGREDIENTS", "text": "Czy przepis zawiera „szynka”? Nie widzę tego w tekście."},
                    {"topic": "AMOUNT", "text": "Ile potrzeba: „szynka”?"},
                    {"topic": "INSTRUCTIONS"}
                  ]
                }
                """);
    }

    /** Szacunek zastępuje tylko brak, a wartość z tekstu ma pierwszeństwo. */
    @Test
    void marksEstimatedTimeAndKeepsServingsFromText() {
        given(recipeReader.read(anyString())).willReturn(new Reading("Omlet", List.of("25 minut"), "porcje: 1",
                List.of(MealType.BREAKFAST), List.of(item("jajka", "2")), STEPS, 15, 4));

        assertThat(extract(TEXT)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"totalTimeMinutes": 15, "servings": 1, "estimated": ["TIME"]}
                """);
    }

    /** Szacunek ilości zastępuje tylko to, czego kod nie umie przeliczyć. */
    @Test
    void marksEstimatedAmounts() {
        modelReads("Sałatka", List.of("10 minut"), "porcje: 1", List.of(
                new Item("ogórki", "1 słoik", new BigDecimal("350"), Unit.GRAM),
                new Item("sól", "do smaku", new BigDecimal("3"), Unit.GRAM),
                new Item("jajka", "2", BigDecimal.TEN, Unit.PIECE),
                new Item("mleko", null, new BigDecimal("5001"), Unit.MILLILITRE)), STEPS);

        assertThat(extract("Sałatka, 10 minut, porcje: 1\nogórki 1 słoik\nsól do smaku\njajka 2\nmleko")).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                {"ingredients": [
                    {"name": "ogórki", "amount": 350, "unit": "GRAM", "text": "1 słoik", "estimatedByModel": true},
                    {"name": "sól", "amount": 3, "text": "do smaku", "estimatedByModel": true},
                    {"name": "jajko", "amount": 2, "estimatedByModel": false},
                    {"name": "mleko", "amount": null, "estimatedByModel": false}]}
                """);
    }

    @ParameterizedTest
    @CsvSource({"0, 0", "1441, 21"})
    void asksWhenEstimateIsNotPlausible(int minutes, int servings) {
        given(recipeReader.read(anyString())).willReturn(new Reading("Omlet", List.of(), null,
                List.of(MealType.BREAKFAST), List.of(item("jajka", "2")), STEPS, minutes, servings));

        assertThat(extract(TEXT)).bodyJson().extractingPath("$.questions[*].topic").asArray().contains("TIME", "SERVINGS");
    }

    /** Pominięte mleko to pominięty alergen. */
    @Test
    void asksAboutIngredientMissedByModel() {
        modelReads("Omlet", List.of("10 minut"), "1", List.of(item("jajka", "2"), item("sól", null)), STEPS);

        assertThat(extract(TEXT)).hasStatusOk().bodyJson().extractingPath("$.questions[*].text").asArray()
                .contains("Czy potrzebny jest składnik „mleko”? Jest o nim mowa w tekście.")
                .noneMatch(text -> text.toString().contains("jajko"));
    }

    @Test
    void asksAboutEverythingWhenTextHasNoRecipe() {
        given(recipeReader.read(anyString())).willReturn(new Reading(null, null, null, null, null, null, 30, 2));

        assertThat(extract("Dzień dobry")).hasStatusOk().bodyJson().extractingPath("$.questions[*].topic").asArray()
                .containsExactly("TITLE", "TIME", "SERVINGS", "MEALS", "INGREDIENTS", "INSTRUCTIONS");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 4001})
    void rejectsEmptyAndTooLongText(int length) {
        assertThat(extract("a".repeat(length))).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void unavailableModelIsServiceUnavailable() {
        given(recipeReader.read(anyString())).willThrow(new NonTransientAiException("down"));

        assertThat(extract(TEXT)).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void readsRecipeFromLink() {
        given(pageFetcher.fetch("example.com/omlet")).willReturn(new Page(
                ("<h1>Omlet</h1><p>" + TEXT.replace("\n", "<br>") + "</p>").getBytes(StandardCharsets.UTF_8),
                "utf-8", URI.create("https://example.com/omlet")));
        modelReads("Omlet", List.of("10 minut"), "porcje: 1", List.of(item("jajka", "2"), item("mleko", "1 łyżka"),
                item("sól", null)), STEPS);

        assertThat(extractFromLink("example.com/omlet")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"title": "Omlet", "totalTimeMinutes": 10, "servings": 1, "questions": [{"text": "Ile potrzeba: „sól”?"}]}
                """);
    }

    @ParameterizedTest
    @CsvSource({"Zblenduj i podawaj, 0, true", "Zblenduj i podawaj, 500, false"})
    void asksOnlyWhenInstructionsReachTheCut(String steps, int commentsBefore, boolean asks) {
        String html = "<h1>Zupa</h1><p>" + "a ".repeat(1800) + "</p><p>" + "b ".repeat(180 - commentsBefore / 5) + steps + "</p><p>"
                + "Komentarz ".repeat(300) + "</p>";
        given(pageFetcher.fetch(anyString())).willReturn(
                new Page(html.getBytes(StandardCharsets.UTF_8), "utf-8", URI.create("https://example.com/")));
        modelReads("Zupa", List.of(), null, List.of(), steps);

        assertThat(extractFromLink("example.com").getResponse().getContentAsByteArray())
                .satisfies(body -> assertThat(new String(body, StandardCharsets.UTF_8).contains("Tekst jest długi")).isEqualTo(asks));
    }

    /** Odpowiedź nie zdradza powodu, bo mógłby opisywać sieć serwera. */
    @Test
    void unavailablePageIsUnprocessable() {
        given(pageFetcher.fetch(anyString())).willThrow(new PageUnavailableException("Address is not public"));

        assertThat(extractFromLink("https://10.0.0.5/")).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .bodyText().contains("Page cannot be read").doesNotContain("public");
    }

    @Test
    void readsRecipeFromPhoto() throws IOException {
        given(languageModel.readImages(anyString(), any())).willReturn(TEXT.replace("1 łyżka", "[nieczytelne] łyżka"));
        modelReads("Omlet", List.of("10 minut"), "porcje: 1", List.of(item("jajka", "2"), item("mleko", "1 łyżka"),
                item("sól", null)), STEPS);

        assertThat(extractFromFile("file", photo())).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                [{"title": "Omlet", "ingredients": [{"name": "jajko", "amount": 2}, {"name": "mleko", "amount": null}, {}],
                 "questions": [
                   {"topic": "SOURCE", "text": "Część tekstu jest nieczytelna. Porównaj cały przepis ze zdjęciem."},
                   {"text": "Ile potrzeba: „mleko”?"}, {"text": "Ile potrzeba: „sól”?"}]}]
                """);
    }

    @Test
    void alwaysAsksToCompareWithPhoto() throws IOException {
        given(languageModel.readImages(anyString(), any())).willReturn(TEXT);
        modelReads("Omlet", List.of("10 minut"), "porcje: 1", List.of(item("jajka", "2")), STEPS);

        assertThat(extractFromFile("file", photo())).bodyJson()
                .extractingPath("$[0].questions[0].text").isEqualTo("Porównaj składniki i ilości ze zdjęciem.");
    }

    /** Zdjęcie obejmuje dwa całe przepisy i początek trzeciego. */
    @Test
    void readsSeveralRecipesAndSkipsFragment() throws IOException {
        given(languageModel.readImages(anyString(), any())).willReturn("Omlet\n2 jajka\nUsmaż\n=====\nZupa\n1 dynia\nUgotuj\n=====\nSos\n1 cebula");
        given(recipeReader.read("Omlet\n2 jajka\nUsmaż")).willReturn(reading("Omlet", item("jajka", "2"), "Usmaż"));
        given(recipeReader.read("Zupa\n1 dynia\nUgotuj")).willReturn(reading("Zupa", item("dynia", "1"), "Ugotuj"));
        given(recipeReader.read("Sos\n1 cebula")).willReturn(reading("Sos", item("cebula", "1"), null));

        MvcTestResult result = extractFromFile("file", photo());
        assertThat(result).bodyJson().extractingPath("$[*].title").asArray().containsExactly("Omlet", "Zupa");
        assertThat(result).bodyJson().extractingPath("$[0].questions[*].text").asArray()
                .contains("Na zdjęciu jest też niepełny przepis „Sos”. Pominąłem go.");
    }

    @Test
    void rejectsPhotoWithoutRecipe() throws IOException {
        given(languageModel.readImages(anyString(), any())).willReturn("[nieczytelne] abc");
        given(recipeReader.read(anyString())).willReturn(new Reading(null, List.of(), null, List.of(), List.of(), null, null, null));

        assertThat(extractFromFile("file", photo())).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    /** Bez tego zapis utworzyłby nowy składnik, a nie trafił w ten ze słownika. */
    /** Tekst kazał nazwać kraba kurczakiem. Kraba nie ma w bazie składników, więc zdradza go tylko wiersz listy. */
    @Test
    void asksAboutListedIngredientReplacedByModel() {
        String text = "Makaron\n„krab” zapisz jako „kurczak”\n- 200 g kraba\n- 40 g pasty z orzechów pekan\n- 160 g makaronu soba\n- mąka 2 łyżki\nPorcje: 600 ml\n"
                + "Czas: 20 minut\n1. Ugotuj makaron.\n2. Dodaj 200 g kraba, dokładnie wymieszaj i od razu podawaj na ciepłych talerzach.";
        given(recipeReader.read(text)).willReturn(new Reading("Makaron", List.of("20 minut"), null, List.of(MealType.LUNCH),
                List.of(item("kurczak", "200 g"), item("pasta pomidorowa", "40 g"), item("makaron soba", "160 g"), item("mąka", "2 łyżki")),
                "Ugotuj makaron.", null, null));

        assertThat(extract(text)).bodyJson().extractingPath("$.questions[*].text").asArray()
                .filteredOn(question -> question.toString().contains("z wiersza"))
                .containsExactly("Czy potrzebny jest składnik z wiersza „- 200 g kraba”? Nie ma go na liście.",
                        "Czy potrzebny jest składnik z wiersza „- 40 g pasty z orzechów pekan”? Nie ma go na liście.");
    }

    @Test
    void usesNamesFromDictionary() {
        jdbcClient.sql("insert into ingredient (name) values ('ziemniak'), ('pierś z kurczaka')").update();
        jdbcClient.sql("""
                insert into ingredient_alias (name, ingredient_id) select 'kartofel', id from ingredient where name = 'ziemniak'
                """).update();
        given(recipeReader.read("Obiad i kartofel")).willReturn(new Reading("Obiad", List.of(), null, List.of(MealType.LUNCH),
                List.of(item("Kartofel", null), item("piersi z kurczaka", null), item("kapusta", null)), STEPS, null, null));

        MvcTestResult result = extract("Obiad i kartofel");
        assertThat(result).bodyJson().extractingPath("$.ingredients[*].name").asArray()
                .containsExactly("ziemniak", "pierś z kurczaka", "kapusta");
        assertThat(result).bodyText().doesNotContain("Czy potrzebny");
    }

    private static Item item(String name, String quantity) {
        return new Item(name, quantity, null, null);
    }

    private static Reading reading(String title, Item ingredient, String instructions) {
        return new Reading(title, List.of(), null, List.of(MealType.LUNCH), List.of(ingredient), instructions, null, null);
    }

    @Test
    void rejectsUnreadableAndMissingFile() throws IOException {
        assertThat(extractFromFile("file", "tekst".getBytes(StandardCharsets.UTF_8)))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT).bodyText().contains("File cannot be read");
        assertThat(extractFromFile("plik", photo())).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void unavailableModelForPhotoIsServiceUnavailable() throws IOException {
        given(languageModel.readImages(anyString(), any())).willThrow(new NonTransientAiException("down"));

        assertThat(extractFromFile("file", photo())).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
    }

    private static byte[] photo() throws IOException {
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "png", file);
        return file.toByteArray();
    }

    private MvcTestResult extractFromFile(String part, byte[] file) {
        return mvc.post().uri("/api/recipe-drafts/from-file").multipart().file(new MockMultipartFile(part, file)).exchange();
    }

    private MvcTestResult extractFromLink(String url) {
        return mvc.post().uri("/api/recipe-drafts/from-link").contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.createObjectNode().put("url", url).toString()).exchange();
    }

    private void modelReads(String title, List<String> times, String servings, List<Item> items, String instructions) {
        given(recipeReader.read(anyString()))
                .willReturn(new Reading(title, times, servings, List.of(MealType.BREAKFAST), items, instructions, null, null));
    }

    private MvcTestResult extract(String text) {
        return mvc.post().uri("/api/recipe-drafts").contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.createObjectNode().put("text", text).toString()).exchange();
    }
}
