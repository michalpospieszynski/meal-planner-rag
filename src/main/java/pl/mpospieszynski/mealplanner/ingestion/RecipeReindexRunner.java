package pl.mpospieszynski.mealplanner.ingestion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import pl.mpospieszynski.mealplanner.catalog.RecipeService;

/** Przelicza nieaktualne embeddingi po starcie aplikacji, tylko w profilu {@code reindex}. */
@Component
@Profile("reindex")
class RecipeReindexRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RecipeReindexRunner.class);

    private final RecipeService recipeService;

    RecipeReindexRunner(RecipeService recipeService) {
        this.recipeService = recipeService;
    }

    @Override
    public void run(ApplicationArguments args) {
        log.info("Reindexing finished: {} recipes updated", recipeService.reindex());
    }
}
