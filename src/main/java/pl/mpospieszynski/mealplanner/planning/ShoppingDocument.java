package pl.mpospieszynski.mealplanner.planning;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;

/**
 * Lista zakupów do wydruku, taka jak na stronie. Planów nie zapisujemy, więc strona przysyła gotowe teksty.
 * Trafiają tylko do pliku tej samej osoby. Limity chronią serwer przed ogromnym dokumentem.
 */
record ShoppingDocument(
        @NotBlank @Size(max = 200) String title,
        @NotEmpty @Size(max = 5) List<@NotNull @Valid Section> sections,
        @JsonAnySetter @Size(max = 0, message = "must be a supported field") Map<String, Object> unknownFields) {

    /** Zakupy w jednym sklepie albo część „Kup samodzielnie”. */
    record Section(
            @NotBlank @Size(max = 200) String name,
            @NotEmpty @Size(max = 300) List<@NotNull @Valid Item> items) {
    }

    record Item(@NotBlank @Size(max = 300) String name, @NotBlank @Size(max = 100) String amount) {
    }
}
