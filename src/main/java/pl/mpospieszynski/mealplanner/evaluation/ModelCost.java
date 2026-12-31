package pl.mpospieszynski.mealplanner.evaluation;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Koszt płatnych pytań od startu aplikacji, liczony z tokenów i cen w dolarach za milion tokenów. */
@Component
@ConditionalOnProperty("mealplanner.evaluation.max-cost-usd")
class ModelCost {

    private final MeterRegistry meterRegistry;
    private final double maxCost;
    private final double inputPrice;
    private final double outputPrice;

    ModelCost(
            MeterRegistry meterRegistry,
            @Value("${mealplanner.evaluation.max-cost-usd}") double maxCost,
            @Value("${mealplanner.evaluation.input-price-usd}") double inputPrice,
            @Value("${mealplanner.evaluation.output-price-usd}") double outputPrice) {
        this.meterRegistry = meterRegistry;
        this.maxCost = maxCost;
        this.inputPrice = inputPrice;
        this.outputPrice = outputPrice;
    }

    boolean limitReached() {
        return cost() >= maxCost;
    }

    String usage() {
        return "Tokeny: %.0f wejściowych, %.0f wyjściowych. Koszt: %.3f USD.".formatted(
                tokens("input"), tokens("output"), cost());
    }

    private double cost() {
        return (tokens("input") * inputPrice + tokens("output") * outputPrice) / 1_000_000;
    }

    private double tokens(String type) {
        return meterRegistry.find("gen_ai.client.token.usage").tag("gen_ai.token.type", type).counters().stream()
                .mapToDouble(Counter::count).sum();
    }
}
