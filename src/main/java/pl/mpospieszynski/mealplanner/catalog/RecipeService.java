package pl.mpospieszynski.mealplanner.catalog;

import java.util.List;
import java.util.Optional;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class RecipeService {

    private static final int SEARCH_LIMIT = 10;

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

    Recipe add(NewRecipe newRecipe) {
        return save(null, newRecipe);
    }

    /**
     * Liczy embedding przed zapisem, więc gdy model nie działa, do bazy nic nie trafia.
     * Gdy przepis z takim kluczem już istnieje, zastępuje go w całości. Klucz {@code null} zawsze tworzy nowy.
     */
    public Recipe save(String importKey, NewRecipe newRecipe) {
        float[] embedding = embeddingModel.embed(newRecipe.title() + "\n" + newRecipe.instructions());
        return recipeRepository.save(importKey, newRecipe, embedding, embeddingModelName);
    }

    List<RecipeMatch> search(String query) {
        return recipeRepository.findNearest(embeddingModel.embed(query), embeddingModelName, SEARCH_LIMIT);
    }

    Optional<Recipe> findById(long id) {
        return recipeRepository.findById(id);
    }
}
