package pl.mpospieszynski.mealplanner.catalog;

import java.util.List;

/** Ocenia dokładniej przepisy znalezione przez wyszukiwanie. Niczego nie dodaje ani nie usuwa. */
interface RecipeReranker {

    /** Zwraca te same przepisy z nową punktacją, od najlepszego. Przepisy z ostrzeżeniem zostają za pewnymi. */
    List<RecipeMatch> rerank(String query, List<RecipeMatch> candidates);
}
