# Ewaluacja

Retrieval i generowanie mierzymy osobno, inaczej nie wiadomo, co się zepsuło.

## Zbiór testowy
- Na start 50 zapytań, docelowo 100+: proste, wieloograniczeniowe, z negacją, nieprecyzyjne
  oraz takie, na które w bazie nie ma odpowiedzi.
- Każde ma ręcznie ocenione przepisy w skali 0-3.
- Do oceny trafia suma wyników wszystkich wariantów, żeby nie faworyzować jednego.
- Podział na część do strojenia i część odłożoną, używaną tylko do raportu.
- Zapytania wygenerowane przez LLM wymagają ręcznego sprawdzenia.

## Metryki retrievalu
Recall@20 (przed rerankingiem), nDCG@10, MRR, opóźnienie p50 i p95.

## Metryki planu
| Metryka | Sposób pomiaru | Cel |
|---|---|---|
| Naruszenia twardych ograniczeń | kod | 0 |
| Przepisy spoza wyników wyszukiwania w planie | kod | 0 |
| Opis odwołujący się do przepisów spoza planu w wyniku końcowym | kod | 0 |
| Przepisy innego użytkownika w wynikach lub planie | kod | 0 |
| Podział na dwa sklepy, gdy wystarczał jeden | kod | 0 |
| Poprawnie odczytana prośba: dni, posiłki, liczba osób, ograniczenia | kod | próg po pierwszym pomiarze |
| Powtórzenia przepisów | kod | 0, o ile użytkownik ich nie chce |
| Poprawna odmowa przy braku przepisów | kod | próg po pierwszym pomiarze |
| Wartość resztek jako procent wartości zakupów, bez produktów trwałych | kod | próg po pierwszym pomiarze |
| Zgodność uzasadnienia z przepisem | LLM jako sędzia | próg po pierwszym pomiarze |
| Dopasowanie do preferencji | LLM jako sędzia | próg po pierwszym pomiarze |

Sędziego sprawdzamy na próbce ocenionej ręcznie i podajemy zgodność.

## Metryki odczytu przepisu z pliku (propozycja)
Zbiór: zdjęcia, skany i PDF-y po polsku z ręcznie przygotowanym poprawnym wynikiem.

| Metryka | Sposób pomiaru | Cel |
|---|---|---|
| Poprawnie odczytane składniki, ilości i jednostki | kod | próg po pierwszym pomiarze |
| Wykryte braki wśród faktycznych braków | kod | próg po pierwszym pomiarze |
| Wartości zmyślone zamiast oznaczenia braku | kod | próg po pierwszym pomiarze |

## Porównanie wariantów
| Wariant | Recall@20 | nDCG@10 | MRR | p95 | Koszt / zapytanie |
|---|---|---|---|---|---|
| A. tylko pełnotekstowe | | | | | |
| B. tylko wektorowe | | | | | |
| C. hybrydowe + RRF | | | | | |
| D. C + reranker 1 | | | | | |
| E. C + reranker 2 | | | | | |

Tabela pozostaje pusta do pierwszego uruchomienia. Jeśli reranking nie pomoże, też to raportujemy.

## Uruchamianie
- testy deterministyczne: przy każdym buildzie
- ewaluacja retrievalu: przy zmianach w wyszukiwaniu, build pada przy spadku poniżej linii bazowej
- ewaluacja z LLM: ręcznie lub cyklicznie, bo kosztuje
- wynik zapisuje commit, konfigurację, modele i datę
