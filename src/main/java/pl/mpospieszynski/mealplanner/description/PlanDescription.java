package pl.mpospieszynski.mealplanner.description;

import java.util.List;

/** Pusta lista zdań oznacza, że żadna próba nie przeszła kontroli. {@code attempts} to liczba prób. */
record PlanDescription(List<PlanDescriber.Sentence> sentences, int attempts) {
}
