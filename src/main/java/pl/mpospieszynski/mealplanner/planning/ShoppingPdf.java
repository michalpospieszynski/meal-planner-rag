package pl.mpospieszynski.mealplanner.planning;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

/** Rysuje listę zakupów na stronach A4, z kratką do odhaczenia przy każdej pozycji. Wymiary są w punktach (1/72 cala). */
final class ShoppingPdf implements AutoCloseable {

    /** Czcionka z biblioteki PDFBox. Ma polskie litery, których nie mają standardowe czcionki PDF. */
    private static final String FONT = "/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf";

    private static final float MARGIN = 50;
    private static final float WIDTH = PDRectangle.A4.getWidth() - 2 * MARGIN;
    private static final float TITLE_SIZE = 18;
    private static final float SECTION_SIZE = 14;
    private static final float TEXT_SIZE = 11;
    private static final float LINE = 15;
    private static final float ROW_GAP = 7;
    private static final float BOX = 10;
    private static final float NAME_LEFT = MARGIN + BOX + 10;
    private static final float COLUMN_GAP = 15;
    private static final float AMOUNT_WIDTH = 150;

    private final PDDocument document = new PDDocument();
    private final PDFont font;
    private PDPageContentStream page;

    /** Linia, na której stanie następny tekst. */
    private float y;

    private ShoppingPdf() throws IOException {
        try (InputStream file = PDDocument.class.getResourceAsStream(FONT)) {
            font = PDType0Font.load(document, file);
        }
        newPage();
    }

    static byte[] write(ShoppingDocument list) {
        try (ShoppingPdf pdf = new ShoppingPdf()) {
            pdf.document.getDocumentInformation().setTitle(list.title());
            pdf.paragraph(list.title(), TITLE_SIZE);
            list.sections().forEach(pdf::section);
            pdf.page.close();
            ByteArrayOutputStream file = new ByteArrayOutputStream();
            pdf.document.save(file);
            return file.toByteArray();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private void section(ShoppingDocument.Section section) {
        try {
            y -= SECTION_SIZE;
            // Nagłówek nie zostaje sam na dole strony.
            startPageUnlessFits(SECTION_SIZE + 3 * LINE);
            paragraph(section.name(), SECTION_SIZE);
            for (ShoppingDocument.Item item : section.items()) {
                row(item);
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private void paragraph(String text, float size) throws IOException {
        for (String line : wrap(text, size, WIDTH)) {
            startPageUnlessFits(size);
            text(line, MARGIN, y, size);
            y -= size * 1.4f;
        }
    }

    private void row(ShoppingDocument.Item item) throws IOException {
        List<String> amount = wrap(item.amount(), TEXT_SIZE, AMOUNT_WIDTH);
        float amountWidth = 0;
        for (String line : amount) {
            amountWidth = Math.max(amountWidth, width(line, TEXT_SIZE));
        }
        float right = MARGIN + WIDTH;
        List<String> name = wrap(item.name(), TEXT_SIZE, right - amountWidth - COLUMN_GAP - NAME_LEFT);
        int lines = Math.max(name.size(), amount.size());
        startPageUnlessFits((lines - 1) * LINE);
        page.addRect(MARGIN, y - 1, BOX, BOX);
        page.stroke();
        for (int i = 0; i < lines; i++) {
            if (i < name.size()) {
                text(name.get(i), NAME_LEFT, y, TEXT_SIZE);
            }
            if (i < amount.size()) {
                text(amount.get(i), right - width(amount.get(i), TEXT_SIZE), y, TEXT_SIZE);
            }
            y -= LINE;
        }
        y -= ROW_GAP;
    }

    private void text(String line, float x, float baseline, float size) throws IOException {
        page.beginText();
        page.setFont(font, size);
        page.newLineAtOffset(x, baseline);
        page.showText(line);
        page.endText();
    }

    /** Dzieli tekst na wiersze między słowami, a za długie słowo w środku. */
    private List<String> wrap(String text, float size, float maxWidth) throws IOException {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : printable(text).split(" ")) {
            if (!line.isEmpty() && width(line + " " + word, size) > maxWidth) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (!line.isEmpty()) {
                line.append(' ');
            }
            for (int character : word.codePoints().toArray()) {
                if (!line.isEmpty() && width(line + Character.toString(character), size) > maxWidth) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                line.appendCodePoint(character);
            }
        }
        lines.add(line.toString());
        return lines;
    }

    /** Zamienia każdy odstęp na spację, a znak, którego czcionka nie ma, np. emoji, na znak zapytania. Bez tego PDFBox zgłasza błąd. */
    private String printable(String text) {
        StringBuilder printable = new StringBuilder();
        text.codePoints().forEach(character -> {
            if (Character.isWhitespace(character) || Character.isSpaceChar(character)) {
                printable.append(' ');
            } else {
                printable.appendCodePoint(hasGlyph(character) ? character : '?');
            }
        });
        return printable.toString().strip().replaceAll(" +", " ");
    }

    private boolean hasGlyph(int character) {
        try {
            font.encode(Character.toString(character));
            return true;
        } catch (IllegalArgumentException missing) {
            return false;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private float width(String text, float size) throws IOException {
        return font.getStringWidth(text) / 1000 * size;
    }

    private void startPageUnlessFits(float height) throws IOException {
        if (y - height < MARGIN) {
            page.close();
            newPage();
        }
    }

    private void newPage() throws IOException {
        PDPage sheet = new PDPage(PDRectangle.A4);
        document.addPage(sheet);
        page = new PDPageContentStream(document, sheet);
        y = PDRectangle.A4.getHeight() - MARGIN - TITLE_SIZE;
    }

    @Override
    public void close() throws IOException {
        document.close();
    }
}
