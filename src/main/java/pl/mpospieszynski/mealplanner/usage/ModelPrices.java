package pl.mpospieszynski.mealplanner.usage;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Ceny modeli w dolarach za milion tokenów, według nazwy modelu. */
@ConfigurationProperties("mealplanner")
record ModelPrices(Map<String, Price> modelPrices) {

    record Price(BigDecimal input, BigDecimal output) {
    }

    /** {@code null}, gdy ceny nie ma w konfiguracji. */
    BigDecimal cost(String model, int inputTokens, int outputTokens) {
        Price price = modelPrices == null ? null : modelPrices.get(model);
        return price == null ? null : price.input().multiply(BigDecimal.valueOf(inputTokens))
                .add(price.output().multiply(BigDecimal.valueOf(outputTokens)))
                .movePointLeft(6);
    }
}
