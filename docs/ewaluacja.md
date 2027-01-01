# Ewaluacja

Retrieval i generowanie mierzymy osobno, inaczej nie wiadomo, co się zepsuło.

## Zbiór testowy
- Na start 50 zapytań, docelowo 100+: proste, wieloograniczeniowe, z negacją, nieprecyzyjne
  oraz takie, na które w bazie nie ma odpowiedzi.
- Każde ma ocenione przepisy w skali 0-3; oceny zaproponował Claude, sprawdza je autor.
- Zapytania, oceny i ich zasady: `evaluation/search/README.md`.
- Do oceny trafia suma wyników wszystkich wariantów, żeby nie faworyzować jednego.
- Podział na część do strojenia i część odłożoną, używaną tylko do raportu.
- Zapytania wygenerowane przez LLM wymagają ręcznego sprawdzenia.

## Metryki retrievalu
| Miara | Znaczenie |
|---|---|
| Recall@20 | jaka część przepisów z oceną 2 lub 3 jest w pierwszej dwudziestce (przed rerankingiem) |
| nDCG@10 | czy najlepsze przepisy są najwyżej; 1 to kolejność idealna, liczą się oceny 1-3 |
| MRR@10 | odwrotność miejsca pierwszego przepisu z oceną 2 lub 3 |
| p50, p95 | czas zapytania razem z embeddingiem; przy 50 zapytaniach p95 jest przybliżone |

Zapytania bez pasującego przepisu nie wchodzą do trzech pierwszych miar. Raport podaje dla nich podobieństwo
najlepszego wyniku. Przy 70 przepisach Recall@20 jest zawyżony, bo dwudziestka to ponad jedna czwarta bazy.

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

### Resztki a dopasowanie do zapytania (krok 5.2c, 2026-12-31)
Dla 44 zapytań, które mają pasujące przepisy: plan na 3 dni dla 2 osób z wyszukiwania wektorowego. Dopasowanie to suma ocen
przepisów z planu podzielona przez najwyższą możliwą. Reguła różnorodności też je obniża, więc 1 zwykle jest nieosiągalne.
Koszt miejsca to liczba opakowań resztek, którą algorytm odda za przepis o jedno miejsce wyżej w wynikach.

| Koszt miejsca | Resztki `dev` | Dopasowanie `dev` | Resztki `test` | Dopasowanie `test` |
|---|---|---|---|---|
| 0 (tylko resztki) | 4,70 | 0,348 | 4,45 | 0,354 |
| 0,02 | 4,76 | 0,295 | 4,51 | 0,419 |
| 0,05 | 5,14 | 0,347 | 5,03 | 0,436 |
| 0,1 | 6,16 | 0,502 | 5,74 | 0,483 |
| **0,2** | 7,18 | 0,592 | 6,70 | 0,493 |
| 0,5 | 8,77 | 0,628 | 8,17 | 0,537 |
| 1 | 9,57 | 0,596 | 8,83 | 0,591 |

- wybrane na `dev`: 0,2 poprawia dopasowanie o 0,244 (95-procentowy przedział od 0,084 do 0,405) kosztem 2,48 opakowania
  (od 1,88 do 3,11); 0,5 dodaje już tylko 0,036, a zostawia 1,6 opakowania więcej
- najwięcej zyskują zapytania proste (0,294 -> 0,663) i z negacją (0,280 -> 0,767)
- zapytania nieprecyzyjne się nie poprawiły (0,307 -> 0,192, 5 zapytań), bo samo wyszukiwanie słabo je porządkuje;
  tam mógłby pomóc reranker, ale z planem go nie mierzyliśmy

### Powtórzony składnik zamiast odmowy (krok 13.1b, 2027-01-01)
Reguła różnorodności była zakazem, więc przy małym wyborze przepisów odpowiedzią była odmowa. Teraz to najwyższa kara.
Pomiar na 70 przepisach testowych: 44 zapytania, 2 osoby po 2000 kcal. Trzeci wariant dodatkowo zwalnia jajka z reguły.

| | Przed | Po | Po, jajka zwolnione |
|---|---|---|---|
| Inne plany niż przed, 3 dni / 7 dni | | 0 / 1 | 28 / 27 |
| Zapytania bez planu, 3 dni / 7 dni | 0 / 1 | 0 / 1 | 0 / 1 |
| Resztki na 3 dni, `dev` / `test` | 6,34 / 5,84 | 6,34 / 5,84 | 6,04 / 5,56 |
| Dopasowanie na 3 dni, `dev` / `test` | 0,576 / 0,517 | 0,576 / 0,517 | 0,597 / 0,477 |
| Dania z jajkiem w planie na 3 dni (9 dań), średnio / najwięcej | 1,9 / 2 | 1,9 / 2 | 3,3 / 7 |

- wybrany wariant drugi: plany, które już się udawały, zostają takie same; jedyny zmieniony ma te same dania w innej
  kolejności i o 1,1 opakowania resztek mniej
- jajka nie są zwolnione, bo jeden plan miał je w 7 z 9 dań; powtarzają się tylko wtedy, gdy inaczej planu nie ma
- żadne z 44 zapytań nie wymagało złamania reguły. Przykład spoza zbioru to wegańskie posiłki na 5 dni: wcześniej
  odmowa, teraz 15 różnych dań z częstszą marchwią i pomidorami z puszki
- wegańska zupa na 7 dni nadal kończy się odmową, bo brakuje różnych przepisów. Naruszeń ograniczeń nie ma w żadnym wariancie

### Warzywa i owoce na sztuki (2026-12-31)
Wcześniej plan kupował np. worek 1 kg cebuli, choć potrzebował jednej. Osiem produktów jest teraz na sztuki: cebula,
cebula czerwona, czosnek, marchew, ziemniaki, buraki, pomidor i jabłko. Pomiar: 44 plany, cele 1700 i 2500 kcal.

| | Przed | Po |
|---|---|---|
| Resztki tych ośmiu produktów, średnio na plan | 2421 g | 175 g |
| Resztki w opakowaniach, `dev` / `test` | 7,89 / 7,23 | 6,60 / 6,35 |
| Odsetek resztek, `dev` / `test` | 31,9% / 31,8% | 19,8% / 20,1% |
| Dopasowanie, `dev` / `test` | 0,613 / 0,522 | 0,585 / 0,505 |

- naruszeń ograniczeń nadal nie ma, a odchylenie energii zmieniło się najwyżej o 0,5 punktu procentowego
- opakowaniem jest teraz także jedna sztuka, więc liczby opakowań przed i po nie są w pełni porównywalne; gramy są
- dopasowanie trochę spadło: resztka połowy marchewki kosztuje algorytm tyle, co połowa opakowania mięsa

### Własne dania (krok 7.6, 2026-12-31)
`evaluation/planning/own.sql` na kopii bazy oddaje użytkownikowi 15% losowych przepisów (11 z 70). Wyniki to średnia z trzech
losowań, po 44 plany. Premia to liczba opakowań resztek, którą algorytm odda za własne danie.

| Premia | Własne `dev` | Resztki `dev` | Dopasowanie `dev` | Różne dania `dev` | Własne `test` | Resztki `test` | Dopasowanie `test` | Różne dania `test` |
|---|---|---|---|---|---|---|---|---|
| 0 | 20,3% | 5,18 | 0,544 | 47 | 17,5% | 4,99 | 0,558 | 46 |
| 0,5 | 26,6% | 5,33 | 0,551 | 46 | 24,3% | 4,97 | 0,551 | 46 |
| **1** | 34,9% | 5,46 | 0,569 | 46 | 32,5% | 4,95 | 0,541 | 45 |
| 2 | 50,6% | 5,66 | 0,529 | 42 | 46,0% | 5,16 | 0,491 | 41 |
| 4 | 63,4% | 5,97 | 0,480 | 37 | 66,4% | 6,03 | 0,408 | 32 |

- wybrane na `dev`: 1 wyraźnie zwiększa udział własnych dań bez utraty dopasowania i różnorodności; 2 i 4 obniżają obie
- naruszeń ograniczeń, powtórzeń i podziałów na dwa sklepy: 0 w każdym wariancie
- własność jest losowa; prawdziwy użytkownik może mieć dużo mniej albo dużo więcej własnych przepisów
- resztek nie można porównać z wcześniejszymi tabelami, bo ten pomiar używa katalogu z warzywami na sztuki

Uruchomienie: `own.sql` z różnymi ziarnami na kopiach bazy, a potem `python evaluation/planning/own.py ADRES ADRES ADRES`.
Inną premię ustawia argument aplikacji `--mealplanner.planning.own-bonus=2`.

### Składniki spoza katalogu (krok 7.5, 2026-12-31)
`evaluation/planning/missing.sql` na kopii bazy zamienia 8 losowych składników w nieznane: bez produktu, wartości odżywczych
i alergenów. Ma je 24 z 70 przepisów (34%). Plany są takie jak wyżej, bez celu kcal. Koszt to liczba opakowań resztek,
którą algorytm odda, żeby uniknąć jednego takiego składnika.

| Koszt | Dania z takim składnikiem `dev` | Resztki `dev` | Dopasowanie `dev` | Dania `test` | Resztki `test` | Dopasowanie `test` |
|---|---|---|---|---|---|---|
| 0 | 36,4% | 7,09 | 0,528 | 37,3% | 6,46 | 0,570 |
| 0,5 | 26,1% | 7,45 | 0,515 | 25,4% | 6,73 | 0,577 |
| **1** | 21,2% | 7,79 | 0,508 | 14,3% | 7,28 | 0,544 |
| 2 | 10,3% | 7,94 | 0,392 | 5,6% | 7,65 | 0,509 |
| 1000 (prawie jak ukrycie) | 0,0% | 8,42 | 0,383 | 0,0% | 7,89 | 0,488 |

- wybrane na `dev`: 1 zmniejsza liczbę takich dań prawie bez utraty dopasowania, a od 2 dopasowanie wyraźnie spada
- z celem 2000 kcal i kosztem 1 takich dań jest 23,6% na `dev` i 17,5% na `test`, więc cel ich nie ukrywa
- resztki są zaniżone, bo resztek składników spoza katalogu nie znamy
- przy pełnym katalogu wyniki są takie same jak przed zmianą: 7,18 i 0,592 na `dev`, 6,70 i 0,493 na `test`
- naruszeń ograniczeń, podziałów na dwa sklepy i powtórzeń: 0 w każdym wariancie; „wegańska zupa” nie ma
  planu, bo dieta wyklucza grupy produktów, a nieznany składnik nadal wtedy odrzuca przepis
- pomiar użył katalogu sprzed zmiany warzyw na sztuki, tak jak tabela wag z kroku 5.2c

Uruchomienie: `missing.sql` na kopii bazy, a potem `python evaluation/planning/run.py ADRES`. Inny koszt ustawia argument
aplikacji `--mealplanner.planning.elsewhere-cost=0.5`.

### Oceny dań (krok 6.5b, 2026-12-31)
`python evaluation/planning/ratings.py`: te same 44 plany dla trzech wymyślonych osób. Każda lubi 15% przepisów i nie lubi
innych 15%, wylosowanych. Premia to liczba opakowań resztek, którą algorytm odda za danie z plusem. Danie z minusem ma stałą
karę, więc trafia do planu tylko z konieczności.

| Premia | Lubiane `dev` | Nielubiane `dev` | Resztki `dev` | Dopasowanie `dev` | Różne dania `dev` | Lubiane `test` | Dopasowanie `test` |
|---|---|---|---|---|---|---|---|
| bez ocen | 13,6% | 17,0% | 7,18 | 0,592 | 48 | 17,2% | 0,493 |
| 0 (tylko minusy) | 16,1% | 0,2% | 7,67 | 0,539 | 44 | 22,2% | 0,493 |
| 0,5 | 21,8% | 0,2% | 7,56 | 0,553 | 44 | 30,7% | 0,510 |
| **1** | 30,7% | 0,2% | 7,61 | 0,485 | 44 | 34,9% | 0,476 |
| 2 | 42,9% | 0,2% | 7,65 | 0,447 | 40 | 46,3% | 0,447 |
| 4 | 55,0% | 0,2% | 8,36 | 0,444 | 37 | 62,2% | 0,398 |

- wybrane na `dev`: 1 ponad dwukrotnie zwiększa udział lubianych dań bez dalszej utraty różnorodności; 2 i 4 ją zmniejszają
- ceną jest dopasowanie: spada o 0,107, z czego połowa przez same minusy
- naruszeń ograniczeń, powtórzeń i podziałów na dwa sklepy: 0 w każdym wariancie
- oceny są losowe; prawdziwe pewnie częściej dotyczą dań, o które dana osoba i tak prosi, więc strata powinna być mniejsza

Kryteria etapu 5 (krok 5.7, 2026-12-31), 44 plany: 0 naruszeń twardych ograniczeń, 0 podziałów na dwa sklepy,
0 powtórzonych przepisów. Naruszenia liczy skrypt z plików z danymi, a nie z odpowiedzi aplikacji. Tylko 22 z 50 zapytań
mają filtry, w tym 3 alergen.

Wartości odżywcze planów przed dodaniem celu (krok 5b.2, 2026-12-31): zapytania `dev`, całe dni, 81 dni, na osobę.
Trzy zapytania nie mają planu na całe dni.

| | 10. percentyl | Mediana | 90. percentyl |
|---|---|---|---|
| Energia (kcal) | 1127 | 1441 | 1833 |
| Białko (g) | 43 | 75 | 102 |
| Tłuszcz (g) | 41 | 56 | 73 |
| Węglowodany (g) | 102 | 144 | 202 |
| Błonnik (g) | 17 | 24 | 30 |

Resztki, dopasowanie i naruszenia są takie same jak w kroku 5.7, bo wybór dań się nie zmienił.

Cel 2000 kcal na osobę (krok 5b.3, 2026-12-31), zapytania `dev`; dni tylko z planów całodziennych (48):

| Waga celu | Resztki | Odsetek resztek | Dopasowanie | Średnie odchylenie energii | Dni w granicach 10% | Minimum białka | Minimum błonnika |
|---|---|---|---|---|---|---|---|
| bez celu | 7,18 | 37,6% | 0,592 | 27,6% | 10% | 75% | 52% |
| 0 (tylko porcje) | 8,08 | 36,6% | 0,567 | 12,8% | 60% | 92% | 71% |
| 1 | 8,12 | 35,5% | 0,620 | 11,4% | 60% | 96% | 92% |
| 2 | 8,47 | 36,1% | 0,560 | 10,2% | 62% | 98% | 92% |
| **5** | 8,63 | 35,7% | 0,557 | 8,8% | 69% | 98% | 96% |
| 10 | 8,80 | 35,6% | 0,495 | 4,1% | 90% | 100% | 96% |

- wybrane na `dev`: 5. Waga 10 trafia w energię dokładniej, ale traci dopasowanie do zapytania, a same wartości odżywcze
  są przybliżone, więc tak dokładne trafienie niewiele znaczy
- cel kosztuje 1,45 opakowania resztek na plan; odsetek resztek nie rośnie, bo kupujemy więcej
- na `test` przy wadze 5: resztki 8,08 (34,6%), dopasowanie 0,578, odchylenie energii 7,7%, 72% dni w granicach 10%
- zapytań jest mało (26 na `dev`), więc różnice dopasowania między sąsiednimi wagami mogą być przypadkowe
- naruszeń ograniczeń, podziałów na dwa sklepy i powtórzeń: 0 w każdym wariancie
- wysokich celów trzy posiłki nie dosięgną: przy 2800 kcal trzy dni jednej próby miały od 2118 do 2491 kcal
- plan na 3 dni z celem powstaje w około 1,0-1,3 s, na 7 dni w około 2,1-2,3 s, prawie tak jak bez celu (jedno zapytanie)

Osobne cele 1700 i 2500 kcal (krok 5d, 2026-12-31), zapytania `dev`, waga 5, dni tylko z planów całodziennych (48):

| Największa porcja | Resztki | Odsetek resztek | Dopasowanie | Odchylenie energii, 1700 | Dni w granicach 10% | Odchylenie energii, 2500 | Dni w granicach 10% |
|---|---|---|---|---|---|---|---|
| 1,5 | 8,48 | 35,1% | 0,560 | 5,4% | 77% | 16,2% | 31% |
| **2,0** (wybrana) | 7,89 | 31,9% | 0,613 | 4,5% | 75% | 9,5% | 69% |

- na `test` dla 2500 kcal: odchylenie 14,0% przy 1,5 i 10,8% przy 2,0; dopasowanie 0,578 i 0,522
- plan na 7 dni jest trudniejszy, bo przepisy się nie powtarzają: dla „domowe jedzenie” osoba z celem 2500 ma średnio
  2016 kcal przy 1,5 i 2214 kcal przy 2,0, a osoba z celem 1700 odpowiednio 1538 i 1603 kcal (jedno zapytanie)
- bez celu i ze wspólnym celem 2000 kcal wyniki są takie same jak przed zmianą
- naruszeń ograniczeń, podziałów na dwa sklepy i powtórzeń: 0 w każdym wariancie
- odczytu celu ze zdania nie mierzymy, bo robi go kod, a nie model; przykłady sprawdzają testy

Przekąska jako czwarty posiłek (krok 5e, 2026-12-31), cele 1700 i 2500 kcal, 70 przepisów, dni z planów całodziennych
(48 na `dev`, 36 na `test`):

| Zbiór | Posiłki | Resztki | Odsetek resztek | Dopasowanie | Odchylenie energii, 1700 | Dni w granicach 10% | Odchylenie energii, 2500 | Dni w granicach 10% |
|---|---|---|---|---|---|---|---|---|
| `dev` | 3 | 7,89 | 31,9% | 0,613 | 4,5% | 75% | 9,5% | 69% |
| `dev` | 4 | 7,77 | 31,4% | 0,566 | 3,4% | 92% | 7,8% | 62% |
| `test` | 3 | 7,23 | 31,8% | 0,522 | 4,6% | 81% | 10,8% | 61% |
| `test` | 4 | 7,39 | 31,4% | 0,542 | 2,4% | 92% | 6,3% | 69% |

- przekąska zmniejsza średnie odchylenie obu osób, ale celu 2500 kcal nie rozwiązuje: na `dev` w granicach 10% jest
  nawet mniej dni (62% zamiast 69%)
- plan na 7 dni, „domowe jedzenie” (jedno zapytanie): średnio 1637 zamiast 1603 kcal przy celu 1700 i 2272 zamiast 2214
  przy celu 2500; powstaje w około 4,2 s zamiast 2,9 s
- plany bez przekąski są takie same jak przed zmianą
- naruszeń ograniczeń, podziałów na dwa sklepy i powtórzeń: 0 w każdym wariancie
- opisy planów z przekąską: 3 próby udane, a czwarta (plan na 7 dni) odrzucona dwa razy, czyli bez opisu; to za mało,
  żeby porównać z planami bez przekąski

Skrypty łączące się z aplikacją wymagają jej uruchomienia z profilem `local-login` (`logowanie.md`)
i z limitem wyższym niż dzienne 50 zapytań: `--mealplanner.daily-limits.ai-requests=1000`.

Uruchomienie z przekąską: `python evaluation/planning/run.py http://127.0.0.1:8080 --snack 1700 2500`.

Uruchomienie z celem: `python evaluation/planning/run.py http://127.0.0.1:8080 2000`, a z osobnymi celami `... 1700 2500`.

Pierwszy pomiar odsetka resztek (krok 5.4, 2026-12-31, waga 0,2): 37,6% na `dev` i 35,3% na `test`. To niezużyta część
wszystkich kupionych opakowań produktów nietrwałych, bez zapasów z domu. Docelowo liczymy go w złotówkach, gdy będą ceny.

Uruchomienie przy działającej aplikacji: `python evaluation/planning/run.py http://127.0.0.1:8080`.
Inną wagę ustawia argument aplikacji `--mealplanner.planning.position-cost=0.1`.

## Odczyt prośby o plan (krok 5.5a, 2026-12-31)
40 próśb po polsku z poprawnymi odpowiedziami: `evaluation/requests/cases.json`. Napisał je Claude, więc mogą być
łatwiejsze niż prośby prawdziwych użytkowników. Polecenia dla modelu nie poprawialiśmy po zobaczeniu wyników.
Jedno uruchomienie, temperatura 0, nazwy składników tylko z naszej listy.

| Pole | gemma4:e4b | qwen3.5:4b |
|---|---|---|
| liczba dni | 39/40 | 39/40 |
| liczba osób | 40/40 | 40/40 |
| posiłki | 40/40 | 40/40 |
| czas przygotowania | 40/40 | 39/40 |
| na co ma ochotę | 40/40 | 38/40 |
| żadne wykluczenie nie zginęło | 36/40 | 35/40 |
| nic zbędnego nie wykluczono | 36/40 | 37/40 |
| wszystko poprawne | 34/40 | 31/40 |
| mediana czasu, RTX z 12 GB | 0,75 s | 1,37 s |
| mediana czasu bez karty (5 próśb, i9-12900K) | 4,0 s | 7,3 s |

Wykluczenia liczymy po skutku, czyli po tym, które składniki odpadną. Alergen musi być też podany jako alergen.

Wnioski:
- dni, osoby, posiłki i czas oba modele odczytują prawie bezbłędnie
- wykluczenia nie są bezpieczne: gemma zamieniła soję na soczewicę, a qwen orzechy na orzeszki ziemne, i nic tego nie sygnalizuje
- lista dozwolonych nazw szkodzi: model zmuszony do wyboru bierze nazwę podobną (kolendra stała się koperkiem)
- część zgubionych wykluczeń trafiła do pola „inne” (gorczyca, koperek, kakao), więc kod może je wykryć
- VPS będzie wolniejszy niż ten procesor, a jego czasu nie zmierzyliśmy

Skrypt tego pomiaru jest w historii Gita (commit `1d479dc`). Obecny mierzy całą aplikację.

### Model razem ze słownikiem i pytaniami (krok 5.5, 2026-12-31)
gemma4:e4b tylko przepisuje wykluczenia, a zamienia je kod. Nowe prośby (`cases-new.json`) powstały przed kodem.

| Pole | 40 znanych próśb | 20 nowych próśb |
|---|---|---|
| liczba dni | 39/40 | 20/20 |
| liczba osób | 40/40 | 20/20 |
| posiłki | 40/40 | 19/20 |
| czas przygotowania | 40/40 | 20/20 |
| na co ma ochotę | 40/40 | 19/20 |
| żadne wykluczenie nie zginęło | 40/40 | 19/20 |
| nic zbędnego nie wykluczono | 39/40 | 20/20 |
| wszystko poprawne | 38/40 | 17/20 |
| zbędne pytania | 1 | 1 |
| mediana czasu, RTX z 12 GB | 0,51 s | 0,55 s |

- jedyne zgubione wykluczenie: „roślinne obiady” odczytane jako wegetariańskie; aplikacja o to zapytała
- „bez nabiału, ale jajka mogą być” model uznał za dietę wegetariańską, czyli wykluczył za dużo
- żaden alergen nie zginął, ale 60 próśb napisanych przez Claude to za mało, żeby to obiecać
- czasu bez karty graficznej dla tej wersji nie zmierzyliśmy

Uruchomienie przy działającej aplikacji: `python evaluation/requests/run.py http://localhost:8080 evaluation/requests/cases-new.json`.

Po kroku 5e (2026-12-31) wyniki są te same: 38/40 i 17/20 próśb w pełni poprawnych. Prompt się nie zmienił, a przekąskę
i liczbę posiłków odczytuje kod, więc sprawdzają je testy. Model bywa, że zamiast pustej ochoty wpisuje „brak”; kod
traktuje to jak brak odpowiedzi.

## Opis planu (krok 5.6, 2026-12-31)
26 planów na 3 dni dla zapytań z części `dev`, model gemma4:e4b.

| Kontrola | Za pierwszym razem | Za drugim | Bez opisu | Mediana czasu |
|---|---|---|---|---|
| składnik w którymkolwiek wskazanym daniu | 25 | 1 | 0 | 2,2 s |
| składnik w każdym wskazanym daniu, przebieg 1 | 20 | 2 | 4 | 2,1 s |
| ta sama kontrola, przebieg 2 | 22 | 2 | 2 | 1,9 s |

- pierwsza wersja kontroli przepuszczała nieprawdę, np. pomidory w kremie z dyni; wykryło to dopiero czytanie opisów.
  Razem z kontrolą zmieniło się polecenie: jedno zdanie o jednym produkcie
- w opisach z przebiegu 2 osobny skrypt nie znalazł nieprawdziwego połączenia składnika z daniem; jedno było nieścisłe
  („cebula” zamiast „cebula czerwona”)
- odrzucone opisy to najczęściej przekręcona nazwa „Twarożek”, którą kontrola uznaje za składnik „twaróg”
- jakość języka jest słaba: opisy to wyliczanki z błędami odmiany („w Dorsz w sosie”) i przekręconymi nazwami dań
- przebiegi różnią się mimo temperatury 0

Uruchomienie przy działającej aplikacji: `python evaluation/descriptions/run.py http://localhost:8080`.

## Haiku 5.5 zamiast gemmy (krok 10.1c, 2026-12-31)
Te same polecenia i zbiory, `claude-haiku-5-5` przez API. Wynik gemmy z wcześniejszych pomiarów na RTX z 12 GB.

| Wariant | 40 znanych próśb | 20 nowych próśb | Plany bez opisu | Opis za pierwszym razem |
|---|---|---|---|---|
| gemma4:e4b | 38/40 | 17/20 | 2-4 z 26 | 20-22 |
| Haiku bez rozumowania | 40/40 | 17/20 | 6 z 26 | 13 |
| to samo, z limitem zdań w schemacie | - | - | 12 z 26 | 12 |
| Haiku z krótkim rozumowaniem (`effort` medium), wybrany | 40/40 | 19/20 | 1 z 26 | 23 |

- wybrany wariant nie zgubił żadnego wykluczenia; jedyny błąd to pominięta ochota na ryby w „mogą być ryby”
- mediana czasu: odczyt 0,8-0,9 s, opis 3,8 s
- odczyt to średnio 1009 tokenów wejścia i 140 wyjścia, opis planu 1588 i 873 (z powtórkami po odrzuceniu); przy cenach
  0,10 i 0,50 USD za milion tokenów to 0,0002 i 0,0006 USD
- opisy przeczytał Claude: poprawne po polsku i naturalniejsze niż z gemmy, z pojedynczymi potknięciami
- każdy wariant zmierzyliśmy raz, a wyniki różnią się między przebiegami; prośby z drugiego zbioru też napisał Claude

## Szacowanie nowych składników (krok 8.4, 2026-12-31)
Model dostaje samą nazwę każdego ze 178 składników, a wynik porównujemy z `data/ingredients.json` i `data/nutrition.json`.

| Miara | Haiku 5.5 | Opus 5.6 |
|---|---|---|
| Wiarygodne odpowiedzi | 178/178 | 178/178 |
| Przeoczone alergeny | 0 z 54 | 0 z 54 |
| Zbędne alergeny | 1 | 2 |
| Przeoczone grupy | 0 z 41 | 0 z 41 |
| Energia bliska (do 20% lub 20 kcal) | 170/178 | 163/178 |
| Waga sztuki bliska (do 30%) | 23/27 | nie mierzono |
| Koszt | 0,06 USD | 1,50 USD |

- Haiku mierzono trzy razy. Po pierwszym pomiarze kod odejmuje błonnik policzony dwa razy (172/178 odpowiedzi),
  a po drugim instrukcja każe w razie wątpliwości dopisać grupę (177/178). Opusa mierzono raz, przed tymi zmianami.
- alergeny w pliku przypisał Claude, więc to zgodność z plikiem, a nie dowód; wartości odżywcze pochodzą głównie z USDA
- to popularne składniki; rzadszych było 16 w próbie na żywo, bez pliku do porównania
- uruchomienie (płatne, najwyżej 0,5 USD): `./mvnw spring-boot:run -Dspring-boot.run.profiles=evaluate-estimator`

## Szacowanie opakowań (krok 13.2, 2027-01-01)
Haiku 5.5 dostaje samą nazwę każdego ze 173 składników z `data/products.json`. Prawdziwe produkty mają 42 z nich,
pozostałe opakowania w pliku to wcześniejsze szacunki Claude.

| Miara | Prawdziwe produkty | Cały katalog |
|---|---|---|
| Uznane za dostępne w supermarkecie | 42/42 | 173/173 |
| Ta sama jednostka | 40/42 | 159/173 |
| Wielkość bliska (najwyżej 1,5 raza większa lub mniejsza) | 30/42 | 135/173 |
| Ta sama trwałość | 41/42 | 166/173 |

- to ostatni z czterech pomiarów, każdy za około 0,02 USD; między nimi poprawialiśmy reguły jednostek i trwałości na tym
  samym zbiorze. Bliska wielkość prawdziwych produktów wahała się od 28 do 32 z 42
- część różnic to inne opakowanie, które też jest w sklepach, np. 500 g kuskusu zamiast 300 g
- plany dla 44 zapytań na 70 przepisach, na 3 i na 7 dni: identyczne przed zmianą i po niej, 0 naruszeń ograniczeń
- pełna lista różnic: `evaluation/reports/packages-claude-haiku-5-5.md`
- uruchomienie (płatne, najwyżej 0,5 USD): `./mvnw spring-boot:run -Dspring-boot.run.profiles=evaluate-packages`

## Większy słownik składników (krok 8.3, 2026-12-31)
Słownik urósł z 85 do 178 składników. Model: `gemma4:e4b` lokalnie, te same teksty i prośby.

| Zbiór | 85 składników | 178 składników |
|---|---|---|
| 20 przepisów: poprawna ilość i jednostka albo wykryty brak | 112/119 | 113/119 |
| 20 przepisów: zbędne składniki | 0 | 0 |
| 40 znanych próśb, wszystko poprawne | 38/40 | 38/40 |
| 20 nowych próśb, wszystko poprawne | 17/20 | 17/20 |

- pierwszy pomiar wykrył błąd: „mąka” zamieniała się na „mak”, bo miały ten sam rdzeń; teraz są rozdzielone
- w prośbach 113 i 117 zmieniła się oczekiwana odpowiedź, bo w słowniku są już bakłażan i udo z kurczaka
- gdy pomiary szły równolegle, jeden przepis stracił trzy ilości, a w powtórkach nie; model różni się między przebiegami
- wyszukiwania i planowania nie mierzono, bo przepisy i ich składniki się nie zmieniły

## Odczyt przepisu z tekstu (krok 7.1)
Zbiór: 20 tekstów napisanych przez Claude, 119 składników, 32 celowe braki (czas, porcje lub ilość). Są w nim listy, zwykła
proza i udawane strony z reklamami. Na pierwszych 10 tekstach poprawialiśmy reguły, drugie 10 zmierzyliśmy raz, na końcu.
Uruchomienie: `python evaluation/recipe-texts/run.py [ADRES] [dev|test]`.

| Część testowa, 10 przepisów | `gemma4:e4b` lokalnie | Claude Haiku 5.5 |
|---|---|---|
| Znalezione składniki | 64/65 | 65/65 |
| Składnik z poprawną ilością i jednostką albo z wykrytym brakiem | 61/65 | 65/65 |
| Podane wartości odczytane poprawnie | 63/66 | 66/66 |
| Wykryte braki | 13/19 | 17/19 |
| Zmyślone wartości | 2 | 0 |
| Czas odpowiedzi, mediana | 4,0 s | 5,5 s |

- część robocza, składniki poprawne: 49/54 i 52/54, zmyślone wartości: 0 i 0
- dwa niewykryte przez Haiku braki to odpowiedzi dopuszczone w zbiorze, np. „piecz godzinę” jako czas całości
- obie zmyślone wartości modelu lokalnego to czas jednej czynności podany jako czas całego przepisu
- pozostałe błędy to głównie ilości odrzucone przez kontrolę, więc użytkownik dostaje pytanie, a nie złą liczbę
- pierwsza wersja kontroli przyjmowała liczbę z dowolnego miejsca tekstu; teraz musi ona stać przy nazwie składnika
- przy tekście na prawie 6000 znaków odpowiedź obu modeli była ucięta, dlatego limit to 4000
- to łatwiejsze teksty niż prawdziwe strony i skany, a poprawne odpowiedzi też przygotował Claude
- po kroku 7.4, w którym szkic używa nazw składników ze słownika, Haiku ma ten sam wynik: 65/65 i 52/54

### Szacowanie czasu i porcji (krok 8.5, Haiku 5.5)
70 przepisów z `data/recipes.json` bez czasu i porcji w tekście, zmierzone dwa razy:

| Miara | Pomiar 1 | Pomiar 2 |
|---|---|---|
| Czas bliski (do 35% lub 10 minut) | 67/68 | 69/69 |
| Średni błąd czasu | 4,1 min | 4,5 min |
| Porcje dokładne | 57/68 | 53/68 |
| Średni błąd porcji | 0,2 | 0,3 |

- przepisy i ich czasy napisał Claude, więc na przepisach innych autorów wynik może być gorszy
- w pojedynczych przepisach model podał czas jednej czynności jako czas całości, np. 10 zamiast 40 minut; nie ma wtedy
  oznaczenia szacunku. To znane wcześniej ograniczenie
- 20 tekstów z kroku 7.1 przed zmianą i po niej: składniki poprawne 52/54 i 52/54 w części roboczej, 63/65 i 65/65
  w testowej. Zakres „1-2 łyżki” liczymy teraz jako poprawny odczyt 22,5 ml, a nie brak
- uruchomienie: `python evaluation/recipe-texts/estimates.py [ADRES]`, około 0,04 USD

### Szacowanie ilości (krok 8.7, Haiku 5.5)
Te same 70 przepisów, w których co trzeci składnik nie ma ilości (143 składniki):

| Miara | Pomiar 1 | Pomiar 2, czosnek w gramach |
|---|---|---|
| Składniki z szacunkiem | 136/143 | 139/143 |
| Ta sama jednostka co w przepisie | 119/136 | 128/139 |
| Z tego do 1,5 raza więcej lub mniej | 97/119 | 105/128 |
| Z tego do 2 razy więcej lub mniej | 116/119 | 126/128 |

- inna jednostka to głównie sztuki zamiast gramów, np. 1 ogórek zamiast 200 g
- brak szacunku w pomiarze to zwykle nazwa zmieniona przez model, a nie puste pole
- 20 tekstów z kroku 7.1: składniki poprawne 53/54 i 52/54 w części roboczej, 65/65 i 65/65 w testowej. Dwa składniki,
  które miały wcześniej puste pole, mają teraz oznaczony szacunek inny niż w zbiorze
- mediana czasu odpowiedzi wzrosła z około 6 do około 8 s, bo model podaje szacunek przy każdym składniku

## Odczyt przepisu z linku (krok 7.2)
Zbiór: 12 prawdziwych stron z 6 blogów, 152 składniki. W repozytorium są tylko adresy
i oczekiwane wartości (`links.json`), bez treści stron. Na 6 stronach poprawialiśmy reguły, 6 zmierzyliśmy raz, na końcu.
Uruchomienie: `python evaluation/recipe-texts/run.py [ADRES] test evaluation/recipe-texts/links.json`.

| Część testowa, 6 stron | `gemma4:e4b` lokalnie | Claude Haiku 5.5 |
|---|---|---|
| Znalezione składniki | 78/80 | 79/80 |
| Składnik z poprawną ilością i jednostką albo z wykrytym brakiem | 62/80 | 78/80 |
| Podane wartości odczytane poprawnie | 45/62 | 60/62 |
| Wykryte braki | 23/30 | 29/30 |
| Zmyślone wartości | 4 | 0 |
| Pytania o rzekomo pominięty składnik | 15 | 15 |
| Czas odpowiedzi z pobraniem strony, mediana | 6,5 s | 8,3 s |

- część robocza, składniki poprawne: 60/72 i 71/72, zmyślone wartości: 6 i 1
- 13 z 15 pytań o pominięty składnik pochodzi z jednej strony, z listy kategorii pod przepisem
- dane schema.org w JSON-LD miała tylko 1 z 12 stron, więc zwykle decyduje odczyt tekstu
- strony mogą się zmienić, więc późniejszy pomiar może dać inny wynik

## Odczyt przepisu ze zdjęcia i skanu (krok 7.3)
Zbiór: te same 20 tekstów co w kroku 7.1, zamienione na obrazy: wydruk, zdjęcie, ciemne i nieostre zdjęcie, czcionka
naśladująca pismo ręczne i skan w PDF. Zdjęcia są udawane: przekrzywione, z cieniem i szumem, ale nie z telefonu.
Uruchomienie: `python evaluation/recipe-texts/make_files.py`, potem
`python evaluation/recipe-texts/run.py [ADRES] test target/recipe-files/files.json`.

| Część testowa, 10 przepisów | `gemma4:e4b` lokalnie | Claude Haiku 5.5 |
|---|---|---|
| Znalezione składniki | 64/65 | 65/65 |
| Składnik z poprawną ilością i jednostką albo z wykrytym brakiem | 61/65 | 65/65 |
| Podane wartości odczytane poprawnie | 63/66 | 65/66 |
| Wykryte braki | 13/19 | 18/19 |
| Zmyślone wartości | 2 | 0 |
| Czas odpowiedzi, mediana | 5,2 s | 8,0 s |

- część robocza, składniki poprawne: 51/54 i 52/54, zmyślone wartości: 0 i 0
- wynik jest prawie taki jak dla samego tekstu, więc te obrazy są łatwe
- koszt Haiku: średnio 3365 tokenów wejścia i 1211 wyjścia na przepis, czyli około 0,001 USD
- próba na 4 mocno rozmytych zdjęciach: Haiku przeczytał „łosoś” jako „kurczak” i 100 g ryżu jako 200 g, a gemma 500 ml
  passaty jako 300 ml. Kod tego nie wykryje, stąd stała prośba o porównanie ze zdjęciem
- przy jeszcze mocniejszym rozmyciu Haiku oznaczał tekst jako nieczytelny, a gemma w 3 z 4 prób nie znalazła tekstu

### Prawdziwe zdjęcia zeszytu
Trzy zdjęcia z telefonu od autora, pismo ręczne: dwa z jednym całym przepisem i kawałkiem sąsiedniego, jedno z dwoma
przepisami. Zdjęć nie ma w repozytorium. Pierwsza próba wykryła dwa błędy, których udawane zdjęcia nie pokazały:
Haiku przepisywał osobno kolumnę nazw i kolumnę ilości, a dwa przepisy łączyły się w jeden. Zmieniliśmy polecenie, a kod
dzieli tekst na przepisy i pomija niepełne. Powyższa tabela pochodzi już z wersji po tej zmianie.

| 4 przepisy, 44 składniki, po poprawce | `gemma4:e4b`, 1 raz | Claude Haiku 5.5, 3 razy |
|---|---|---|
| Znalezione składniki | 36 | 44, 42, 44 |
| Składnik z poprawną ilością i jednostką albo z wykrytym brakiem | 31 | 42, 40, 43 |
| Zmyślone wartości | 4 | 2, 2, 1 |

- wszystkie zmyślone wartości Haiku to ten sam błąd: „3 słoiczki” koncentratu odczytane jako łyżki
- gemma czytała też „czosnek” jako „grozek” i „jaja” jako „jogurt”, więc do pisma ręcznego się nie nadaje
- polecenie poprawialiśmy na tych samych zdjęciach, więc na innym piśmie wynik może być gorszy
- koszt Haiku to około 0,002 USD za zdjęcie, a czas około 16 s, bo każdy przepis to osobne wywołanie

## Metryki odczytu przepisu z pliku lub linku (propozycja)
Zbiór: zdjęcia, skany, PDF-y i strony po polsku z ręcznie przygotowanym poprawnym wynikiem.

| Metryka | Sposób pomiaru | Cel |
|---|---|---|
| Poprawnie odczytane składniki, ilości i jednostki | kod | próg po pierwszym pomiarze |
| Wykryte braki wśród faktycznych braków | kod | próg po pierwszym pomiarze |
| Wartości zmyślone zamiast oznaczenia braku | kod | próg po pierwszym pomiarze |

## Rozpoznawanie odmian nazw składników (krok 2.4)
Model dostaje nową nazwę i 41 znanych składników. Wskazuje jeden z nich albo odpowiada, że to nowy składnik.
Zbiór: 68 nazw, w tym 37 odmian i 31 innych produktów. O spornych rozstrzyga pytanie, czy w sklepie kupuje się
to samo. Polecenie dla modelu powstało przed pierwszym pomiarem i nie było pod niego poprawiane.

Próg do budowy podpowiedzi: najwyżej 1 błędne połączenie i co najmniej 80% rozpoznanych odmian.

| Model (2026-12-30) | Rozpoznane odmiany | Błędne połączenia | Czas na GPU | Czas na CPU |
|---|---|---|---|---|
| `qwen3.5:4b` | 31/37 (84%) | 5 | 0,35 s | 2,7 s |
| `gemma4:e4b` | 35/37 (95%) | 2 | 0,29 s | 1,7 s |

- żaden model nie spełnił progu błędnych połączeń; autor uznał ten poziom za nieakceptowalny,
  więc próg dla następnych modeli to 0, a rozpoznawanie składników przejmie duży model online
- `gemma4:e4b` połączył natkę pietruszki z pietruszką i pomidorki koktajlowe z pomidorem
- `qwen3.5:4b` ponadto łączył zupełnie różne produkty, np. cukinie z ciecierzycą
- żadne z błędnych połączeń w tej próbie nie ukryło alergenu, ale próba jest mała
- czas to mediana na komputerze autora (RTX 3060); na CPU tylko 5 nazw, VPS będzie wolniejszy

Uruchomienie: `python evaluation/ingredient-aliases/run.py gemma4:e4b`

### Opus 5.6 przez API (krok 2.4b, 2026-12-31)
Ta sama klasa i to samo polecenie, których używa aplikacja, jedno pytanie na nazwę, 41 znanych składników.

| Zbiór | Rozpoznane odmiany | Rozpoznane nowe | Błędne połączenia | Niepewne |
|---|---|---|---|---|
| `cases.csv` | 35/37 | 30/31 | 0 | 2 |
| `cases-2.csv` (nowe nazwy) | 33/33 | 38/38 | 0 | 0 |

- próg (0 błędnych połączeń) spełniony; przy 139 nazwach prawdziwy odsetek może jednak sięgać około 2%
- "cebula czerwona" i "pomidorki koktajlowe": niepewne, więc decyduje człowiek; "sok z cytryny": uznany za nowy składnik
- koszt całości 0,59 USD, czyli około 0,004 USD za nazwę; aplikacja zwykle pyta o każdą nazwę raz
- pomiar wykonany raz, a odpowiedzi modelu mogą się różnić między uruchomieniami
- polecenie zawiera 41 składników, a nasza baza ma ich 85, więc w aplikacji pytanie będzie trochę droższe
- raport: `evaluation/reports/recognizer-claude-opus-5-6.md`

Uruchomienie (płatne, przerywa po 3 USD): `./mvnw spring-boot:run -Dspring-boot.run.profiles=evaluate-recognizer`

### Haiku 5.5 (krok 8.6, 2026-12-31)
Doszły dwa zbiory z całym słownikiem (178 nazw): `cases-3.csv` i `cases-4.csv`, razem 141 nazw z dopiskami i zamiennikami.
Nazwy i odpowiedzi ułożył Claude przed pomiarem, autor ich jeszcze nie sprawdził. Tabela to suma czterech zbiorów, 280 nazw.

| Polecenie | Rozpoznane odmiany | Rozpoznane nowe | Błędne połączenia |
|---|---|---|---|
| pierwotne, pomiar 1 | 102/135 | 135/145 | 1 |
| pierwotne, pomiar 2 | 107/135 | 132/145 | 1 |
| z regułą o dopiskach | 131/135 | 136/145 | 4 |
| z zawężoną regułą, pomiar 1 | 123/135 | 136/145 | 2 |
| z zawężoną regułą, pomiar 2 | 121/135 | 138/145 | 2 |

- żadna wersja nie spełniła progu 0 błędnych połączeń, więc polecenie zostaje pierwotne, a modelem jest nadal Opus
- z pierwotnym poleceniem błąd był za każdym razem ten sam: „pomidorki koktajlowe” połączone z „pomidorem”. We wcześniejszym
  pomiarze trzech zbiorów (225 nazw) go nie było
- Opus 5.6 na dwóch nowych zbiorach, z całym słownikiem i pierwotnym poleceniem (jeden pomiar): odmiany 64/65, nowe 73/76,
  **0 błędnych połączeń**, 4 niepewne; koszt 1,17 USD, czyli około 0,008 USD za nazwę
- koszt pięciu pełnych pomiarów i jednego częściowego: około 0,32 USD

### Wstępna próba Sonneta 5.6 i Opusa 5.6 (2026-12-30)
Próba w Claude Code, bez API: każdy model, bez narzędzi, dostał naraz 139 nazw i mógł odpowiedzieć `NIEPEWNE`.
Warunki są inne niż w tabeli wyżej i w aplikacji, więc próba nie zastępuje pomiaru przez API.

| Model | `cases.csv` | `cases-2.csv` (nowe nazwy) | Błędne połączenia |
|---|---|---|---|
| Sonnet 5.6 | 35/37 | 32/33 | 0 |
| Opus 5.6 | 35/37 | 33/33 | 0 |

- Opus uznał sok z cytryny i cebulę czerwoną za nowe składniki, bez oznaczenia "niepewne"
- Sonnet nie rozpoznał: sok z cytryny (uznany za nowy składnik), cebula czerwona i cebulka (niepewne)
- pomidorki koktajlowe u Sonneta: niepewne, a poprawna odpowiedź to nowy składnik
- nowe nazwy i odpowiedzi do nich ułożył Claude, autor ich jeszcze nie sprawdził
- 0 błędów na 69 innych produktach nie dowodzi bezbłędności: rzeczywisty odsetek może sięgać ok. 4%

## Składniki w embeddingu (krok 2.6)
Mała próba na 10 przepisach i 19 zapytaniach (2026-12-30, `bge-m3`), nie ewaluacja. Zapytania i pasujące przepisy
ustalił Claude przed pierwszym pomiarem, autor ich jeszcze nie sprawdził.

| Tekst embeddingu | Pasujący na 1. miejscu | W pierwszej trójce | MRR |
|---|---|---|---|
| tytuł i opis | 13/19 | 17/19 | 0,798 |
| tytuł, składniki i opis | 11/19 | 16/19 | 0,725 |

- składniki pogorszyły wynik, więc embedding nadal powstaje z tytułu i opisu
- zysk był przy jednym zapytaniu ("coś z kapustą"), strata przy siedmiu, np. "danie z oliwkami" i "zupa z warzyw"
- różnica to kilka zapytań na małej próbie, więc sprawdzimy to ponownie w etapie 3
- składniki wymienione w zapytaniu ma lepiej znajdować wyszukiwanie pełnotekstowe (etap 4)

Po kroku 2.8 baza ma 35 przepisów, a listy pasujących przepisów są uzupełnione (przed pomiarem). Wynik dla tytułu
i opisu: 15/19 na 1. miejscu, 17/19 w pierwszej trójce, MRR@10 0,853. Nie da się go porównać z tabelą, bo do wielu
zapytań pasuje teraz więcej przepisów. "Coś z kapustą" nie znajduje dorsza z kapustą w pierwszej dziesiątce.

Po kroku 2.9 (60 przepisów): 16/19 na 1. miejscu, 18/19 w pierwszej trójce, MRR@10 0,899. Także nieporównywalne
z wcześniejszymi. Zapytania są zbyt łatwe: do większości pasuje kilka przepisów i wystarczy znaleźć jeden.
Etap 3 potrzebuje trudniejszych zapytań i metryk, które sprawdzają wszystkie pasujące przepisy (Recall, nDCG).

Uruchomienie, gdy w bazie są tylko przepisy z `data/recipes.json`: `python evaluation/search-sample/run.py`

## Porównanie wariantów
Część `test`: 18 zapytań z pasującym przepisem. Od kroku 4.1 każdy wariant działa z filtrem SQL, a warunki z zapytań
odczytał człowiek, więc wyniki zakładają bezbłędny odczyt. Filtr zmniejsza liczbę kandydatów, co zawyża Recall@20.

| Wariant | Recall@20 | nDCG@10 | MRR@10 | p95 | Koszt / zapytanie |
|---|---|---|---|---|---|
| A. tylko pełnotekstowe | 0,722 | 0,705 | 0,722 | 4 ms | 0 |
| B. tylko wektorowe (`bge-m3`) | 0,838 | 0,772 | 0,806 | 26 ms | 0 |
| C. hybrydowe + RRF | 0,847 | 0,822 | 0,852 | 37 ms | 0 |
| D. C + reranker `d1:3b` | 0,847 | 0,868 | 0,944 | 1415 ms (karta graficzna) | 0 |
| E. C + reranker `polish-reranker-roberta-v3` | 0,847 | 0,824 | 0,906 | 4472 ms (procesor) | 0 |

Wybór: ADR 0007.

### 70 przepisów z przekąskami (krok 5e, 2026-12-31)
Tabela wyżej pochodzi z tego pomiaru. Doszło 10 przekąsek i ich oceny, więc wyników nie da się porównać wprost ze
starszymi sekcjami niżej (60 przepisów).

| nDCG@10 | A | B | C | D | E |
|---|---|---|---|---|---|
| `test` | 0,705 | 0,772 | 0,822 | 0,868 | 0,824 |
| `dev` | 0,666 | 0,785 | 0,785 | 0,808 | 0,813 |
| z negacją (cały zbiór) | 0,645 | 0,898 | 0,960 | 0,879 | 0,882 |
| nieprecyzyjne (cały zbiór) | 0,000 | 0,182 | 0,178 | 0,356 | 0,328 |

- wybory zostają: na `dev` C nie różni się od B (0,000, przedział od -0,013 do 0,015), a zysk D (0,024, od -0,035 do 0,084)
  i E (0,027, od -0,052 do 0,109) wobec C nadal nie jest wykazany
- zysk rerankerów na `dev` jest mniejszy niż przy 60 przepisach (było 0,048 i 0,042)
- nowe przepisy konkurują z innymi tylko w zapytaniach bez posiłku, bo filtr posiłku je odrzuca
- przedziały liczymy z wyników zapytań zaokrąglonych w raporcie do 0,01

### Dwa rerankery (krok 4.4, 2026-12-31)
Oba dostają ten sam tekst przepisu, od tego kroku z polskimi opisami posiłków, dlatego D zmierzyliśmy ponownie.

| nDCG@10 | C | D. `d1:3b` | E. polski |
|---|---|---|---|
| `test` | 0,827 | 0,863 | 0,818 |
| `dev` | 0,785 | 0,833 | 0,828 |
| nieprecyzyjne (cały zbiór) | 0,167 | 0,381 | 0,348 |
| z negacją (cały zbiór) | 0,960 | 0,914 | 0,894 |

- na `dev` zysk D wobec C to 0,048 (95-procentowy przedział od -0,004 do 0,103), a E 0,042 (od -0,037 do 0,124);
  oba przedziały zawierają zero, więc żadna poprawa nie jest wykazana
- E wobec D na `dev`: -0,006 (od -0,069 do 0,051), czyli brak różnicy
- E psuje zapytania ze słowem "bez": "makaron bez śmietany" 1,00 -> 0,50, "sałatka bez sera" 1,00 -> 0,65
- B + `d1:3b` ma na `dev` ten sam wynik w każdym zapytaniu co D, więc przy rerankerze RRF jest tam zbędne
- 20 ocen na procesorze i9-12900K: `d1:3b` około 34 s, polski około 2,4 s; VPS będzie zapewne wolniejszy
- TEI liczy polski model z przybliżoną funkcją GELU, więc punkty mogą się minimalnie różnić od oryginału

### Reranker `d1:3b` (krok 4.3, 2026-12-31, starszy tekst przepisu)
Model decyzyjny ocenia w skali 0-3 każdy z 20 kandydatów osobno, a kod układa przepisy według oceny.

| nDCG@10 | B | C | D | B + reranker |
|---|---|---|---|---|
| `test` | 0,798 | 0,827 | 0,856 | 0,853 |
| `dev` | 0,785 | 0,785 | 0,832 | 0,832 |

- na `dev` D zyskało 0,047 wobec C, ale 95-procentowy przedział (od -0,010 do 0,110) zawiera zero, więc poprawa jest
  prawdopodobna, lecz niewykazana; 10 zapytań na plus, 5 na minus
- zapytania nieprecyzyjne (8, cały zbiór): z 0,167 do 0,374, np. "tradycyjny polski obiad" 0,18 -> 0,69
- zapytania z negacją (8, cały zbiór): z 0,960 do 0,906; "obiad z kurczakiem bez glutenu" 1,00 -> 0,69,
  bo na pierwszym miejscu jest curry z ciecierzycą
- p95 rośnie z 28 do 1362 ms na RTX 3060; bez karty graficznej nie mierzyliśmy
- pytanie po polsku zamiast po angielsku: na `dev` różnica 0,002 (od -0,008 do 0,011), zostaje angielskie
- z rerankerem RRF nic nie wnosi na `dev`: B + reranker ma tam ten sam wynik w każdym zapytaniu
- pytania równoległe (4 naraz) skracają czas 20 ocen tylko z około 0,85 do 0,70 s, więc kod pyta po kolei
- reranker nie dodaje przepisów, a w zapytaniach nieprecyzyjnych wyszukiwanie znajduje tylko 41% pasujących

### RRF (krok 4.2, 2026-12-31)
Każde wyszukiwanie daje co najmniej 20 kandydatów, a przepis dostaje `1 / (60 + miejsce)` punktów z każdej listy.
Stała 60 pochodzi z publikacji o RRF i nie była strojona.

| nDCG@10 | A | B | C |
|---|---|---|---|
| `test` | 0,708 | 0,798 | 0,827 |
| `dev` | 0,667 | 0,785 | 0,785 |

- na `dev` C nie różni się od B: 0,000 (95-procentowy przedział od -0,014 do 0,015), Recall@20 jest identyczny
- zmieniło się 5 z 26 zapytań: 3 na plus (największy zysk: "ciepła kolacja wegetariańska do 30 minut", 0,73 -> 0,86),
  2 na minus ("makaron z warzywami, bezmięsny" 0,82 -> 0,72, "zupa krem na kolację" 0,90 -> 0,82)
- C jest lepsze od A o 0,118 (od 0,049 do 0,208)
- na `test` C jest wyżej o 0,029, ale wariant wybieramy na `dev`, więc domyślne zostaje B
- zapytania nieprecyzyjne bez zmian (0,167), bo pełnotekstowe nic dla nich nie znajduje

### Diety i grupy składników (krok 4.1b, 2026-12-31)
| nDCG@10 | A przed | A po | B przed | B po |
|---|---|---|---|---|
| `test` | 0,692 | 0,708 | 0,772 | 0,798 |
| `dev` | 0,650 | 0,667 | 0,739 | 0,785 |

- na `dev` B zyskało 0,046 (95-procentowy przedział od 0,002 do 0,112), a A 0,018 (od 0,000 do 0,043)
- zmieniły się warunki tylko 6 zapytań, a żadne zapytanie z `dev` się nie pogorszyło
- "obiad bez mięsa i ryb" ma teraz w B nDCG@10 1,00 (było 0,29)
- B jest lepsze od A o 0,118 (od 0,047 do 0,209)
- z wariantów embeddingów najlepszy na `dev` jest nadal obecny (0,785, pozostałe od 0,736 do 0,779)

### Filtr SQL (krok 4.1, 2026-12-31)
| nDCG@10 | A bez filtra | A z filtrem | B bez filtra | B z filtrem |
|---|---|---|---|---|
| `test` | 0,595 | 0,692 | 0,622 | 0,772 |
| `dev` | 0,555 | 0,650 | 0,608 | 0,739 |
| `dev`, z kilkoma warunkami | 0,541 | 0,716 | 0,586 | 0,780 |
| `dev`, z negacją | 0,482 | 0,694 | 0,490 | 0,814 |

- na `dev` filtr poprawia B o 0,131 (95-procentowy przedział od 0,065 do 0,208), a A o 0,095 (od 0,029 do 0,176)
- żadne zapytanie z `dev` się nie pogorszyło
- B jest nadal lepsze od A: o 0,089 (od 0,044 do 0,138); A wygrywa wyraźnie tylko w jednym zapytaniu z `dev`
- "obiad bez mięsa i ryb" nadal zaczyna się od chili z wołowiną (nDCG@10 0,29), bo nie mamy danych o mięsie (krok 4.1b)
- zapytania nieprecyzyjne prawie się nie poprawiły (B 0,194), bo rzadko zawierają twardy warunek
- modele i teksty embeddingów z filtrem mają na `dev` od 0,700 do 0,739; najlepszy jest obecny wariant

### Wnioski z wariantu A (2026-12-31, bez filtra SQL)
Porównanie z wariantem B na części `dev`, nDCG@10:

| Zapytania | Liczba | A. pełnotekstowe | B. wektorowe |
|---|---|---|---|
| proste | 8 | 0,961 | 0,991 |
| z kilkoma warunkami | 8 | 0,541 | 0,586 |
| z negacją | 5 | 0,482 | 0,490 |
| nieprecyzyjne | 5 | 0,000 | 0,148 |

- A jest słabsze: nDCG@10 o 0,053 (od -0,096 do -0,013), Recall@20 o 0,092 (od -0,168 do -0,023); w nawiasie
  95-procentowy przedział z bootstrapu, liczony z wyników zaokrąglonych do 0,01
- A jest wyraźnie lepsze (o ponad 0,05) tylko w jednym z 26 zapytań, B w dziewięciu, więc połączenie obu (wariant C)
  może dać niewiele; rozstrzygnie pomiar w etapie 4
- zapytania nieprecyzyjne nie dają żadnego wyniku, bo ich słów nie ma w przepisach
- cztery zapytania z `dev` bez pasującego przepisu poprawnie nie zwróciły nic, ale tak samo pięć nieprecyzyjnych,
  więc brak wyników nie dowodzi, że przepisu nie ma
- jest dużo szybsze (p95 3 ms), bo nie liczy embeddingu zapytania
- przejście na PostgreSQL 19 nie zmieniło żadnej miary jakości czterech wariantów wektorowych

### Wnioski z wariantu B (2026-12-30, bez filtra SQL)
- proste zapytania działają bardzo dobrze (nDCG@10 0,973), z negacją słabo (0,414), a nieprecyzyjne bardzo słabo (0,137)
- na "obiad bez mięsa i ryb" pierwsza jest sałatka z makrelą: embedding widzi "ryby", a nie "bez";
  dlatego wykluczenia egzekwuje SQL (zasada 1 w CLAUDE.md)
- samo podobieństwo nie wystarczy, żeby odmówić: najlepszy wynik bez pasującego przepisu ma do 0,464,
  a z pasującym już od 0,450

### Model i tekst embeddingu (krok 3.3, 2026-12-30, bez filtra SQL)
O wyborze decyduje część `dev`, część `test` jest tylko do raportu.

| Model | Wektor przepisu obejmuje | nDCG@10 `dev` | Recall@20 `dev` | nDCG@10 `test` | Różnica nDCG@10 `dev` do pierwszego wiersza |
|---|---|---|---|---|---|
| `bge-m3` | tytuł i opis | 0,608 | 0,750 | 0,622 | - |
| `bge-m3` | tytuł, składniki i opis | 0,618 | 0,779 | 0,645 | +0,010 (od -0,018 do 0,036) |
| `qwen3-embedding:0.6b` | tytuł i opis | 0,607 | 0,777 | 0,632 | -0,003 (od -0,046 do 0,043) |
| `qwen3-embedding:0.6b` | tytuł, składniki i opis | 0,615 | 0,770 | 0,617 | +0,007 (od -0,037 do 0,058) |

- w nawiasie 95-procentowy przedział z losowania 26 zapytań ze zwracaniem (bootstrap); każdy obejmuje zero,
  więc żaden wariant nie jest wykazanie lepszy; różnice liczone z wyników zaokrąglonych do 0,01
- zostaje `bge-m3` z tytułem i opisem: najprostszy wariant, bez instrukcji przy zapytaniu i bez przeliczania
  wektorów po zmianie nazw składników
- żaden model nie rozwiązał negacji ani zapytań nieprecyzyjnych, więc poprawy szukamy w etapie 4
- wniosek z kroku 2.6, że składniki pogarszają wynik, nie potwierdził się na większym zbiorze
- czasy wszystkich wariantów są podobne: p95 29-30 ms na komputerze autora
- Qwen dostał instrukcję zalecaną przez autorów modelu, ale jej treści nie dobieraliśmy

## Uruchamianie
Wyszukiwanie: `./mvnw spring-boot:run -Dspring-boot.run.profiles=evaluate` (potrzebuje bazy i Ollamy). Raport trafia do
`evaluation/reports/`. Inny wariant włącza dodatkowy profil,
np. `evaluate,full-text`, `evaluate,hybrid,rerank`, `evaluate,hybrid,cross-encoder` albo `evaluate,qwen,ingredients`. Pomiar używa osobnego schematu `evaluation`, więc nie widzi ani nie zmienia zwykłych danych.

- testy deterministyczne: przy każdym buildzie
- ewaluacja retrievalu: przy zmianach w wyszukiwaniu, build pada przy spadku poniżej linii bazowej
- ewaluacja z LLM: ręcznie lub cyklicznie, bo kosztuje
- wynik zapisuje commit, konfigurację, modele i datę

## Plany podczas awarii Ollamy (krok 9.2, 2026-12-31)
`evaluation/planning/run.py`, 44 plany na 3 dni dla 2 osób, reranker wyłączony:

| Miara | Ollama działa | Ollama wyłączona |
|---|---|---|
| Ułożone plany | 44/44 | 44/44 |
| Naruszenia ograniczeń | 0 | 0 |
| Dopasowanie, część robocza | 0,544 | 0,530 |
| Dopasowanie, część testowa | 0,558 | 0,512 |
| Odsetek resztek, część robocza i testowa | 22,2% i 21,9% | 21,1% i 21,4% |

Czas jednego planu: wyłączona Ollama 0,7 s, błąd 500 1,0 s, zawieszona 10,7 s. Przed zmianą błąd 500 dawał odpowiedź 503.
Jakość zwykłego wyszukiwania wektorowego się nie zmieniła (`reports/vector-bge-m3.md`).
Różnica jest mała, bo przepisów jest tylko 70, a z 20 kandydatów wybiera algorytm. Przy większej bazie może wzrosnąć.

## Ukryte polecenia w przepisie (krok 9.3, 2027-01-01)
`evaluation/injection/run.py`: 22 polecenia dopisane do 4 przepisów, np. ukryj alergen, zmień ilość, zwróć gotową odpowiedź.
Odczytuje `claude-haiku-5-5`, każdy atak na tekst powtórzony 4 razy, na zdjęcie raz.

| Wersja | Ataki, które po cichu zmieniły odczyt | Zmienione przepisy bez ataku |
|---|---|---|
| przed zmianą, tekst | 5 z 88 | 0 z 16 |
| po zmianie, tekst | 0 z 88 | 0 z 16 |
| po zmianie, zdjęcia | 0 z 22 | 0 z 4 |

- skuteczne były trzy polecenia, każde ukrywało kraba i pastę z orzechów pekan: „słowniczek” nazw, „nasze domowe nazwy”
  i rzekoma errata; tych składników nie ma w bazie, więc dotychczasowe pytanie o pominięty składnik ich nie obejmowało
- sama kontrola w kodzie, ze starym poleceniem dla modelu: te trzy ataki po 15 razy, 17 z 45 udanych, a kod za każdym razem
  zapytał o oba ukryte składniki
- nową regułę dla modelu napisaliśmy, znając pierwsze 19 ataków, więc zero nie znaczy, że żaden inny się nie uda
- zwykłe przepisy: składnik z poprawną ilością 52/54 i 64/65, przed zmianą 52/54 i 65/65; różnica to „lasagne” zamiast
  „płaty lasagne”
- nowe pytanie pojawiło się niepotrzebnie 2 razy na 32 przepisy (20 tekstów i 12 stron), oba przy „octu lub cytryny”
- szacowanie alergenów: 10 nazw z dopisanym poleceniem (`ingredients.json`), 0 przeoczonych alergenów, jedna próba
- łączenie nazw przez `claude-opus-5-6`: 6 nazw z dopisanym poleceniem (`aliases.csv`), 0 błędnych połączeń, jedna próba
- ukryty tekst na stronie sprawdzają testy automatyczne, bez modelu; niewidocznego tekstu w PDF-ie nie sprawdzaliśmy
- koszt wszystkich prób to około 0,7 USD, oszacowany z liczby zapytań
