package pl.mpospieszynski.mealplanner;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import pl.mpospieszynski.mealplanner.catalog.Allergen;
import pl.mpospieszynski.mealplanner.catalog.FoodGroup;
import pl.mpospieszynski.mealplanner.catalog.MealType;
import pl.mpospieszynski.mealplanner.catalog.Micronutrient;

/** Brak nazwy na stronie ukryłby przed użytkownikiem odczytane wykluczenie. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ChatPageTests {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void pageIsServedAtRoot() {
        assertThat(mvc.get().uri("/")).hasStatusOk().hasForwardedUrl("index.html");
        assertThat(mvc.get().uri("/index.html")).hasStatusOk().bodyText().contains("chat.js", "chat.css", "privacy.html");
    }

    /** Bez tych pól i typu przeglądarka nie zaproponuje instalacji na telefonie. */
    @Test
    void pageCanBeInstalled() {
        assertThat(mvc.get().uri("/index.html")).bodyText().contains("rel=\"manifest\" href=\"manifest.json\"");
        assertThat(mvc.get().uri("/manifest.json")).hasStatusOk()
                .hasContentTypeCompatibleWith("application/json")
                .bodyJson().isLenientlyEqualTo("""
                        {"start_url": "/", "display": "standalone",
                         "icons": [{"sizes": "192x192"}, {"sizes": "512x512"}, {"purpose": "maskable"}]}
                        """);
    }

    @ParameterizedTest
    @EnumSource(Allergen.class)
    void everyAllergenHasName(Allergen allergen) {
        assertThat(script("const ALLERGENS = {")).contains(allergen.name() + ": '");
    }

    @ParameterizedTest
    @EnumSource(MealType.class)
    void everyMealHasName(MealType meal) {
        assertThat(script("const MEALS = {")).contains(meal.name() + ": '");
    }

    @ParameterizedTest
    @EnumSource(Micronutrient.class)
    void everyMicronutrientHasName(Micronutrient micronutrient) {
        assertThat(script("const MICRONUTRIENTS = {")).contains(micronutrient.name() + ": '");
    }

    @ParameterizedTest
    @EnumSource(FoodGroup.class)
    void everyFoodGroupHasName(FoodGroup group) {
        assertThat(script("const GROUPS = {")).contains(group.name() + ": '");
    }

    private String script(String start) {
        String text = new String(
                mvc.get().uri("/chat.js").exchange().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(text).contains(start);
        return text.substring(text.indexOf(start), text.indexOf("};", text.indexOf(start)));
    }
}
