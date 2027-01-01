# ADR 0012: model uzupełnia nowe składniki bez zatwierdzania

Status: przyjęte (2026-12-31)

## Kontekst
Składnik dodany z przepisem użytkownika miał samą nazwę. Danie z nim odpadało, gdy ktoś wykluczył cokolwiek,
a jego wartości odżywcze były nieznane. Autor nie chce, żeby uzupełnianie wymagało pracy ludzi.

## Rozważane warianty
| Wariant | Za | Przeciw |
|---|---|---|
| paczki w repozytorium | dane sprawdza człowiek | przepisy czekają na kolejne wdrożenie |
| podpowiedzi zatwierdza administrator | człowiek widzi każdy alergen | stała praca, z której autor zrezygnował |
| model bez zatwierdzania | działa po kilku minutach, bez pracy | model może się pomylić |

## Decyzja
Zadanie w tle co minutę pyta model z `mealplanner.language-model` o składniki bez alergenów. Na serwerze to Haiku 5.5:
w pomiarze nie przeoczył żadnego alergenu, tak jak Opus 5.6, a kosztował około 25 razy mniej (`docs/ewaluacja.md`).
- Wykluczenia nadal egzekwuje SQL. Wykryty alergen odrzuca danie.
- Alergeny zależne od producenta zostają niesprawdzone. Danie bez wykrytego alergenu trafia więc do planu tylko
  z konieczności i z ostrzeżeniem.
- Kod dopisuje brakującą grupę do alergenu i odwrotnie (np. mleko i nabiał) i odrzuca liczby, które do siebie nie pasują.
- Szacunek jest oznaczony nazwą modelu. Import i zmiana przez administratora go zastępują, a on nie zastępuje niczyich danych.
- Po nieudanej próbie przerwa rośnie od 5 minut do około 2 tygodni, bo pytania są płatne.

## Konsekwencje
- plus: zapis przepisu nie czeka na model, a po awarii nic nie ginie, bo kolejką jest sama tabela składników
- minus: przy dietach nie ma ostrzeżenia, więc przeoczone mięso byłoby niewidoczne; model ma w razie wątpliwości dopisać grupę
- minus: witamin model nie podaje
- koszt zmierzony: około 0,0004 USD za składnik; do Anthropic trafia tylko nazwa

## Uzupełnienie (2027-01-01): opakowania
Składnik bez produktu w katalogu dawał pozycję „kup gdzie indziej”, więc ten sam model podaje też typowe opakowanie,
jego trwałość i to, czy zwykły supermarket w ogóle to sprzedaje.
- To osobne pytanie, żeby nie zmieniać zmierzonego pytania o alergeny.
- Szacunek obowiązuje w obu sklepach i jest w osobnej tabeli, bo import zastępuje całą tabelę produktów.
- Produkt z `data/products.json` zawsze wygrywa z szacunkiem, także gdy jest tylko w jednym sklepie.
- minus: w pomiarze około 3/4 wielkości było bliskich prawdziwym; pomyłka zmienia liczbę opakowań i resztki, a nie alergeny
- minus: model nie wie, w którym sklepie produkt naprawdę jest
