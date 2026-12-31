package pl.mpospieszynski.mealplanner.extraction;

/** Plik nie jest obsługiwanym zdjęciem ani PDF-em, jest uszkodzony, za duży po rozpakowaniu albo nie ma w nim tekstu. */
class UnreadableFileException extends RuntimeException {

    UnreadableFileException(String message) {
        super(message);
    }

    UnreadableFileException(String message, Throwable cause) {
        super(message, cause);
    }
}
