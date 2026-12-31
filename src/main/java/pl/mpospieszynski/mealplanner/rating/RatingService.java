package pl.mpospieszynski.mealplanner.rating;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pl.mpospieszynski.mealplanner.catalog.RecipeService;

@Service
public class RatingService {

    private final RatingRepository ratingRepository;
    private final RecipeService recipeService;

    RatingService(RatingRepository ratingRepository, RecipeService recipeService) {
        this.ratingRepository = ratingRepository;
        this.recipeService = recipeService;
    }

    /** Według id przepisu: {@code true} to plus, {@code false} to minus. Dania bez oceny nie ma w wyniku. */
    public Map<Long, Boolean> findByRecipe(long userId) {
        return findAll(userId).stream().collect(Collectors.toMap(Rating::recipeId, Rating::liked));
    }

    List<Rating> findAll(long userId) {
        return ratingRepository.findAll(userId);
    }

    /** Cudzy przepis daje taką samą odpowiedź jak nieistniejący, żeby nie zdradzić, że jest w bazie. */
    void rate(long userId, long recipeId, boolean liked) {
        if (recipeService.findById(userId, recipeId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Recipe " + recipeId + " not found");
        }
        ratingRepository.save(userId, recipeId, liked);
    }

    void delete(long userId, long recipeId) {
        ratingRepository.delete(userId, recipeId);
    }
}
