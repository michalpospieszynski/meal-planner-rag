package pl.mpospieszynski.mealplanner.extraction;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/**
 * Przygotowuje zdjęcie dla modelu: obraca je, zmniejsza i zapisuje od nowa jako JPEG. Dzięki temu do dostawcy nie trafiają
 * dane ukryte w pliku, np. miejsce zrobienia zdjęcia.
 */
final class ImageFile {

    /** Wystarcza, żeby odczytać drobny druk, a obraz kosztuje wtedy najwyżej ok. 5000 tokenów. */
    static final int MAX_SIDE = 2000;

    /** Mały plik może mieć ogromne wymiary i zająć całą pamięć. Telefony robią zdjęcia do ok. 48 milionów pikseli. */
    static final long MAX_PIXELS = 50_000_000;

    private static final Set<String> FORMATS = Set.of("jpeg", "png");
    private static final int EXIF_ORIENTATION = 0x0112;

    private ImageFile() {
    }

    static byte[] toJpeg(byte[] file) {
        try {
            return write(turn(shrink(read(file)), quarterTurns(file)));
        } catch (IOException | RuntimeException exception) {
            throw exception instanceof UnreadableFileException unreadable
                    ? unreadable : new UnreadableFileException("Image cannot be decoded", exception);
        }
    }

    static byte[] write(BufferedImage image) throws IOException {
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        ImageIO.write(image, "jpeg", jpeg);
        return jpeg.toByteArray();
    }

    private static BufferedImage read(byte[] file) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(file))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new UnreadableFileException("Unknown file format");
            }
            ImageReader reader = readers.next();
            try {
                if (!FORMATS.contains(reader.getFormatName().toLowerCase())) {
                    throw new UnreadableFileException("Unsupported image format");
                }
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if ((long) width * height > MAX_PIXELS) {
                    throw new UnreadableFileException("Image has too many pixels");
                }
                // Co drugi piksel największych zdjęć. Reszta zmniejszania uśrednia piksele, bo inaczej litery się psują.
                int step = Math.max(1, Math.max(width, height) / (2 * MAX_SIDE));
                ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, param);
            } finally {
                reader.dispose();
            }
        }
    }

    /** Najwyżej o połowę naraz, żeby każdy piksel miał wpływ na wynik. */
    private static BufferedImage shrink(BufferedImage image) {
        BufferedImage current = image;
        do {
            int side = Math.max(current.getWidth(), current.getHeight());
            double scale = Math.min(1, Math.max(0.5, (double) MAX_SIDE / side));
            BufferedImage smaller = new BufferedImage(
                    Math.max(1, (int) Math.round(current.getWidth() * scale)),
                    Math.max(1, (int) Math.round(current.getHeight() * scale)),
                    BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = smaller.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            // Przezroczyste tło zamieniłoby się w czarne.
            graphics.drawImage(current, 0, 0, smaller.getWidth(), smaller.getHeight(), Color.WHITE, null);
            graphics.dispose();
            current = smaller;
        } while (Math.max(current.getWidth(), current.getHeight()) > MAX_SIDE);
        return current;
    }

    private static BufferedImage turn(BufferedImage image, int quarterTurns) {
        if (quarterTurns == 0) {
            return image;
        }
        boolean sideways = quarterTurns % 2 == 1;
        BufferedImage turned = new BufferedImage(
                sideways ? image.getHeight() : image.getWidth(),
                sideways ? image.getWidth() : image.getHeight(),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = turned.createGraphics();
        graphics.translate(turned.getWidth() / 2.0, turned.getHeight() / 2.0);
        graphics.rotate(quarterTurns * Math.PI / 2);
        graphics.translate(-image.getWidth() / 2.0, -image.getHeight() / 2.0);
        graphics.drawImage(image, 0, 0, null);
        graphics.dispose();
        return turned;
    }

    /** Telefon często zapisuje zdjęcie bokiem, a w danych EXIF dopisuje, jak je obrócić. Java tego nie uwzględnia. */
    private static int quarterTurns(byte[] file) {
        try {
            return switch (findOrientation(ByteBuffer.wrap(file))) {
                case 6 -> 1;
                case 3 -> 2;
                case 8 -> 3;
                default -> 0;
            };
        } catch (RuntimeException exception) {
            // Uszkodzone dane EXIF nie są powodem, żeby odrzucić zdjęcie.
            return 0;
        }
    }

    private static int findOrientation(ByteBuffer file) {
        if (file.getShort(0) != (short) 0xFFD8) {
            return 1;
        }
        int position = 2;
        // Segmenty przed właściwym obrazem (0xFFDA): znacznik, długość i treść.
        while ((file.getShort(position) & 0xFF00) == 0xFF00 && file.getShort(position) != (short) 0xFFDA) {
            int length = file.getShort(position + 2) & 0xFFFF;
            byte[] name = new byte[4];
            file.get(position + 4, name);
            if (file.getShort(position) == (short) 0xFFE1 && new String(name, StandardCharsets.US_ASCII).equals("Exif")) {
                return readOrientation(file.slice(position + 10, length - 8));
            }
            position += 2 + length;
        }
        return 1;
    }

    private static int readOrientation(ByteBuffer exif) {
        exif.order(exif.getShort(0) == 0x4949 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        int directory = exif.getInt(4);
        int entries = exif.getShort(directory) & 0xFFFF;
        for (int i = 0; i < entries; i++) {
            int entry = directory + 2 + 12 * i;
            if ((exif.getShort(entry) & 0xFFFF) == EXIF_ORIENTATION) {
                return exif.getShort(entry + 8);
            }
        }
        return 1;
    }
}
