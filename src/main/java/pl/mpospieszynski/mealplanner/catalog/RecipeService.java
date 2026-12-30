package pl.mpospieszynski.mealplanner.catalog;

import java.util.Optional;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
class RecipeService {

    private final RecipeRepository recipeRepository;
    private final EmbeddingModel embeddingModel;
    private final String embeddingModelName;

    RecipeService(
            RecipeRepository recipeRepository,
            EmbeddingModel embeddingModel,
            @Value("${spring.ai.ollama.embedding.model}") String embeddingModelName) {
        this.recipeRepository = recipeRepository;
        this.embeddingModel = embeddingModel;
        this.embeddingModelName = embeddingModelName;
    }

    /** Liczy embedding przed zapisem, więc gdy model nie działa, do bazy nic nie trafia. */
    Recipe add(NewRecipe newRecipe) {
        float[] embedding = embeddingModel.embed(newRecipe.title() + "\n" + newRecipe.instructions());
        return recipeRepository.save(newRecipe, embedding, embeddingModelName);
    }

    Optional<Recipe> findById(long id) {
        return recipeRepository.findById(id);
    }
}
