# ADR 0001: PostgreSQL z pgvector jako baza wektorowa

Status: przyjęte

## Kontekst
Potrzebne są dane relacyjne, filtry, wyszukiwanie pełnotekstowe i wektorowe.

## Decyzja
Jedna baza PostgreSQL z rozszerzeniem pgvector. PostgreSQL jest wymaganiem autora,
szczegóły z sekcji "uwaga" poniżej są propozycją do akceptacji.

## Konsekwencje
- plus: filtry i wektory w jednym zapytaniu, jedna transakcja, prostsze uruchomienie
- minus: przy bardzo dużej skali dedykowana baza może być szybsza, tu skala jest mała
- uwaga: filtrowanie z indeksem przybliżonym może zwrócić za mało wyników. Na start dokładne
  wyszukiwanie bez indeksu, indeks HNSW dopiero, gdy uzasadni go pomiar.
