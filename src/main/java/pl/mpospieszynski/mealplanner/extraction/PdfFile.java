package pl.mpospieszynski.mealplanner.extraction;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;

/** Odczytuje PDF: tekst, a gdy go nie ma, bo to skan, obrazy stron. */
final class PdfFile {

    /** Przepis jest krótki, a książka kucharska w PDF-ie zajęłaby serwer na długo. */
    private static final int MAX_TEXT_PAGES = 10;
    private static final int MAX_SCANNED_PAGES = 3;

    /** Skan bywa podpisany krótkim tekstem, np. nazwą programu. */
    private static final int MIN_TEXT_LENGTH = 100;

    private static final byte[] SIGNATURE = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    /** Dokładnie jedno z pól jest puste. */
    record Content(String text, List<byte[]> scans) {
    }

    private PdfFile() {
    }

    static boolean isPdf(byte[] file) {
        return file.length > SIGNATURE.length && Arrays.equals(file, 0, SIGNATURE.length, SIGNATURE, 0, SIGNATURE.length);
    }

    static Content read(byte[] file) {
        try (PDDocument document = Loader.loadPDF(file)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setEndPage(MAX_TEXT_PAGES);
            String text = stripper.getText(document).strip();
            return text.length() >= MIN_TEXT_LENGTH ? new Content(text, List.of()) : new Content("", renderPages(document));
        } catch (IOException | RuntimeException exception) {
            throw exception instanceof UnreadableFileException unreadable
                    ? unreadable : new UnreadableFileException("PDF cannot be read", exception);
        }
    }

    private static List<byte[]> renderPages(PDDocument document) throws IOException {
        PDFRenderer renderer = new PDFRenderer(document);
        List<byte[]> pages = new ArrayList<>();
        for (int i = 0; i < Math.min(document.getNumberOfPages(), MAX_SCANNED_PAGES); i++) {
            PDPage page = document.getPage(i);
            checkImages(page.getResources());
            PDRectangle size = page.getCropBox();
            float scale = ImageFile.MAX_SIDE / Math.max(size.getWidth(), size.getHeight());
            pages.add(ImageFile.write(renderer.renderImage(i, scale, ImageType.RGB)));
        }
        return pages;
    }

    private static void checkImages(PDResources resources) throws IOException {
        if (resources == null) {
            return;
        }
        for (COSName name : resources.getXObjectNames()) {
            if (resources.isImageXObject(name) && resources.getXObject(name) instanceof PDImageXObject image
                    && (long) image.getWidth() * image.getHeight() > ImageFile.MAX_PIXELS) {
                throw new UnreadableFileException("Scan has too many pixels");
            }
        }
    }
}
