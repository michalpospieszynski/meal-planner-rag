package pl.mpospieszynski.mealplanner.description;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/plan-descriptions")
class DescriptionController {

    private final DescriptionService descriptionService;

    DescriptionController(DescriptionService descriptionService) {
        this.descriptionService = descriptionService;
    }

    /** Osobno od planu, żeby plan nie czekał na model i działał także bez niego. */
    @PostMapping
    PlanDescription describe(@Valid @RequestBody NewDescription request) {
        return descriptionService.describe(request);
    }
}
