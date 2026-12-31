package pl.mpospieszynski.mealplanner.planning;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/plans")
class PlanController {

    private final PlanService planService;

    PlanController(PlanService planService) {
        this.planService = planService;
    }

    /** Tylko oblicza plan i niczego nie zapisuje. */
    @PostMapping
    StorePlan plan(@Valid @RequestBody NewPlan request) {
        return planService.plan(request);
    }

    /** Zwraca cały nowy plan: zmienia jeden posiłek i przelicza zakupy. Też niczego nie zapisuje. */
    @PostMapping("/swaps")
    StorePlan swap(@Valid @RequestBody MealSwap swap) {
        return planService.swap(swap);
    }
}
