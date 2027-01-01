package pl.mpospieszynski.mealplanner.usage;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.mpospieszynski.mealplanner.usage.ModelCallRepository.FailureCount;
import pl.mpospieszynski.mealplanner.usage.ModelCallRepository.TaskUsage;

/** Tylko dla administratora, jak całe {@code /api/admin}. */
@RestController
class ModelUsageController {

    private final ModelCallRepository repository;

    ModelUsageController(ModelCallRepository repository) {
        this.repository = repository;
    }

    record ModelUsage(List<TaskUsage> tasks, List<FailureCount> failures) {
    }

    /** {@code days} liczy się razem z dzisiejszym, więc 1 to tylko dziś. */
    @GetMapping("/api/admin/model-usage")
    ModelUsage usage(@RequestParam @Min(1) @Max(90) int days) {
        return new ModelUsage(repository.findUsage(days), repository.findFailures(days));
    }
}
