package pl.mpospieszynski.mealplanner.planning;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import pl.mpospieszynski.mealplanner.planning.ShoppingDocument.Item;
import pl.mpospieszynski.mealplanner.planning.ShoppingDocument.Section;

class ShoppingPdfTests {

    @Test
    void containsSectionsAndPolishLetters() throws IOException {
        String text = read(ShoppingPdf.write(list(
                new Section("Lidl", List.of(new Item("Żółta gęś, ćwikła i źdźbło ńł", "2 × 500 g"))),
                new Section("Kup samodzielnie", List.of(new Item("gałka muszkatołowa", "1\u00a0g"))))));

        assertThat(text).containsSubsequence(
                "Zakupy na 3 dni", "Lidl", "Żółta gęś, ćwikła i źdźbło ńł", "2 × 500 g", "Kup samodzielnie",
                "gałka muszkatołowa", "1 g");
    }

    @Test
    void longListContinuesOnNextPages() throws IOException {
        byte[] file = ShoppingPdf.write(list(new Section("Lidl",
                IntStream.rangeClosed(1, 100).mapToObj(i -> new Item("Produkt " + i + ".", "1 szt.")).toList())));

        try (PDDocument document = Loader.loadPDF(file)) {
            assertThat(document.getNumberOfPages()).isEqualTo(4);
        }
        assertThat(read(file)).contains(IntStream.rangeClosed(1, 100).mapToObj(i -> "Produkt " + i + ".").toList());
    }

    @Test
    void longNamesAreWrappedAndUnknownCharactersReplaced() throws IOException {
        String text = read(ShoppingPdf.write(list(new Section("Lidl", List.of(
                new Item("x".repeat(300), "1 szt."), new Item("Ser 🧀\tżółty\nw plastrach", "1 × 150 g"))))));

        assertThat(text.replaceAll("[^x]", "")).hasSize(300);
        assertThat(text.lines()).allMatch(line -> line.length() < 120);
        assertThat(text).contains("Ser ? żółty w plastrach");
    }

    private static ShoppingDocument list(Section... sections) {
        return new ShoppingDocument("Zakupy na 3 dni", List.of(sections), Map.of());
    }

    private static String read(byte[] file) throws IOException {
        try (PDDocument document = Loader.loadPDF(file)) {
            return new PDFTextStripper().getText(document);
        }
    }
}
