package pl.mpospieszynski.mealplanner.interpretation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/plan-requests")
class InterpretationController {

    private final RequestInterpreter requestInterpreter;

    InterpretationController(RequestInterpreter requestInterpreter) {
        this.requestInterpreter = requestInterpreter;
    }

    record NewRequest(@NotBlank @Size(max = 1000) String text) {
    }

    /** Tylko odczytuje prośbę. Plan powstaje osobno, gdy użytkownik zobaczy, jak została zrozumiana. */
    @PostMapping
    Interpretation interpret(@Valid @RequestBody NewRequest request) {
        return requestInterpreter.interpret(request.text());
    }
}
