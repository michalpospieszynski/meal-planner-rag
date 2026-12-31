package pl.mpospieszynski.mealplanner.extraction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import pl.mpospieszynski.mealplanner.extraction.RecipeFile.Content;
import pl.mpospieszynski.mealplanner.language.LanguageModel;

class RecipeFileTests {

    private final LanguageModel model = mock();
    private final RecipeFile recipeFile = new RecipeFile(model);

    @Test
    void modelCopiesTextFromPhoto() throws IOException {
        modelReads("Omlet\n\n 2 jajka \n");

        assertThat(recipeFile.read(png(300, 200), 4000)).isEqualTo(new Content(List.of(new RecipeText("Omlet\n2 jajka", false)), true));

        assertThat(sentImages()).singleElement().satisfies(image -> {
            assertThat(image.getWidth()).isEqualTo(300);
            assertThat(image.getHeight()).isEqualTo(200);
        });
    }

    @ParameterizedTest
    @CsvSource({"4500, 3000, 2000, 1333", "9000, 1000, 2000, 222", "1000, 2500, 800, 2000"})
    void shrinksLargePhoto(int width, int height, int sentWidth, int sentHeight) throws IOException {
        modelReads("Omlet");

        recipeFile.read(png(width, height), 4000);

        assertThat(sentImages().getFirst().getWidth()).isEqualTo(sentWidth);
        assertThat(sentImages().getFirst().getHeight()).isEqualTo(sentHeight);
    }

    /** Górna krawędź zdjęcia jest czerwona. Po obróceniu ma być tam, gdzie wskazuje EXIF, a sam EXIF ma zniknąć. */
    @ParameterizedTest
    @CsvSource({"1, 100, 5", "6, 195, 50", "3, 100, 95", "8, 5, 50", "99, 100, 5"})
    void turnsPhotoAsExifSays(int orientation, int redX, int redY) throws IOException {
        modelReads("Omlet");
        boolean sideways = orientation == 6 || orientation == 8;
        BufferedImage photo = sideways ? topEdgeRed(100, 200) : topEdgeRed(200, 100);

        recipeFile.read(withOrientation(encode(photo, "jpeg"), orientation), 4000);

        BufferedImage sent = sentImages().getFirst();
        assertThat(sent.getWidth()).isEqualTo(200);
        Color color = new Color(sent.getRGB(redX, redY));
        assertThat(color.getRed()).isGreaterThan(200);
        assertThat(color.getGreen()).isLessThan(80);
        assertThat(new String(sentBytes().getFirst(), StandardCharsets.ISO_8859_1)).doesNotContain("Exif");
    }

    /** Nagłówek obiecuje 100 milionów pikseli, więc pliku nie wolno zacząć rozpakowywać. */
    @Test
    void rejectsImageBomb() throws IOException {
        byte[] png = png(10, 10);
        ByteBuffer.wrap(png).putInt(16, 10_000).putInt(20, 10_000);

        assertUnreadable(png, "too many pixels");
    }

    @Test
    void rejectsOtherFiles() throws IOException {
        assertUnreadable(new byte[0], "Unknown");
        assertUnreadable("<html>".getBytes(StandardCharsets.UTF_8), "Unknown");
        assertUnreadable(encode(new BufferedImage(5, 5, BufferedImage.TYPE_INT_RGB), "gif"), "Unsupported");
        assertUnreadable("%PDF-1.7 uszkodzony".getBytes(StandardCharsets.UTF_8), "PDF");
        then(model).shouldHaveNoInteractions();
    }

    @Test
    void splitsRecipesFromOnePhoto() throws IOException {
        modelReads("=====\nOmlet\n2 jajka\n=====\n\n======\nZupa");

        assertThat(recipeFile.read(png(10, 10), 4000).recipes()).extracting(RecipeText::value)
                .containsExactly("Omlet\n2 jajka", "Zupa");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " \n", "BRAK", "[nieczytelne]\n- [nieczytelne]"})
    void rejectsPhotoWithoutText(String answer) {
        modelReads(answer);

        assertThatExceptionOfType(UnreadableFileException.class).isThrownBy(() -> recipeFile.read(png(10, 10), 4000));
    }

    /** Tekst z PDF-a nie wymaga modelu, więc jest darmowy i dokładny. */
    @Test
    void readsTextFromPdfWithoutModel() throws IOException {
        String step = "Beat the eggs with milk and fry on both sides until golden.";

        Content content = recipeFile.read(pdf(List.of("Omlet", "2 jajka", step, step), 0, null), 4000);

        assertThat(content.fromImage()).isFalse();
        assertThat(content.recipes().getFirst().value()).isEqualTo("Omlet\n2 jajka\n" + step + "\n" + step);
        then(model).shouldHaveNoInteractions();
    }

    @Test
    void modelReadsFirstPagesOfScannedPdf() throws IOException {
        modelReads("Omlet");

        assertThat(recipeFile.read(pdf(List.of("Scanner"), 4, null), 4000).recipes().getFirst().value()).isEqualTo("Omlet");

        assertThat(sentImages()).hasSize(3).allSatisfy(image ->
                assertThat(Math.max(image.getWidth(), image.getHeight())).isBetween(1999, 2001));
    }

    @Test
    void rejectsPdfWithPassword() throws IOException {
        assertUnreadable(pdf(List.of("Omlet"), 0, "haslo"), "PDF");
    }

    private void assertUnreadable(byte[] file, String reason) {
        assertThatExceptionOfType(UnreadableFileException.class)
                .isThrownBy(() -> recipeFile.read(file, 4000)).withMessageContaining(reason);
    }

    private void modelReads(String text) {
        given(model.readImages(anyString(), any())).willReturn(text);
    }

    private List<byte[]> sentBytes() {
        ArgumentCaptor<List<byte[]>> images = ArgumentCaptor.captor();
        then(model).should().readImages(anyString(), images.capture());
        return images.getValue();
    }

    private List<BufferedImage> sentImages() {
        return sentBytes().stream().map(bytes -> {
            try {
                return ImageIO.read(new ByteArrayInputStream(bytes));
            } catch (IOException exception) {
                throw new AssertionError(exception);
            }
        }).toList();
    }

    private static byte[] png(int width, int height) throws IOException {
        return encode(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png");
    }

    private static BufferedImage topEdgeRed(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.RED);
        graphics.fillRect(0, 0, width, 16);
        graphics.dispose();
        return image;
    }

    private static byte[] encode(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        ImageIO.write(image, format, file);
        return file.toByteArray();
    }

    /** Dopisuje na początku pliku JPEG segment EXIF z jednym polem: orientacją. */
    private static byte[] withOrientation(byte[] jpeg, int orientation) {
        ByteBuffer file = ByteBuffer.allocate(jpeg.length + 36);
        file.put(jpeg, 0, 2);
        file.putShort((short) 0xFFE1).putShort((short) 34).put("Exif\0\0".getBytes(StandardCharsets.US_ASCII));
        file.putShort((short) 0x4D4D).putShort((short) 42).putInt(8);
        file.putShort((short) 1).putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) orientation).putShort((short) 0);
        file.putInt(0);
        file.put(jpeg, 2, jpeg.length - 2);
        return file.array();
    }

    private static byte[] pdf(List<String> lines, int scans, String password) throws IOException {
        try (PDDocument document = new PDDocument()) {
            for (int i = 0; i < Math.max(1, scans); i++) {
                PDPage page = new PDPage();
                document.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    if (scans > 0) {
                        content.drawImage(LosslessFactory.createFromImage(document, topEdgeRed(100, 100)), 0, 0, 500, 500);
                    }
                    if (i == 0) {
                        content.beginText();
                        content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                        content.setLeading(16);
                        content.newLineAtOffset(50, 700);
                        for (String line : lines) {
                            content.showText(line);
                            content.newLine();
                        }
                        content.endText();
                    }
                }
            }
            if (password != null) {
                document.protect(new StandardProtectionPolicy(password, password, new AccessPermission()));
            }
            ByteArrayOutputStream file = new ByteArrayOutputStream();
            document.save(file);
            return file.toByteArray();
        }
    }
}
