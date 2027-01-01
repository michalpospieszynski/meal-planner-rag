# Architektura

## Przepływ zapytania
```mermaid
flowchart TD
  A[Zapytanie] --> B[Ekstrakcja ograniczeń do struktury]
  B --> C[Filtr SQL: alergeny, czas, wykluczenia]
  C --> D[Wyszukiwanie wektorowe pgvector]
  C --> E[Wyszukiwanie pełnotekstowe Postgres]
  D --> F[Fuzja RRF]
  E --> F
  F --> G[Reranking]
  G --> H[Algorytm w kodzie: przepisy, porcje, opakowania]
  P[(Katalog produktów i spiżarnia)] --> H
  H --> I[LLM opisuje i uzasadnia plan]
  I --> J{Kod: opis zgodny z planem?}
  J -->|nie, limit prób| I
  J -->|tak| K[Plan, lista zakupów, resztki, opis]
  J -->|próby wyczerpane| L[Plan bez opisu]
```

## Dodawanie przepisu z pliku lub linku (propozycja)
```mermaid
flowchart TD
  A[Zdjęcie, obrazek lub PDF] --> B{PDF z tekstem?}
  B -->|tak| C[Odczyt tekstu z PDF]
  B -->|nie| D[Model wizyjny odczytuje obraz]
  C --> E[Przepis w ustalonej strukturze]
  L[Link do strony] --> N[Bezpieczne pobranie strony]
  N --> O{Dane schema.org/Recipe?}
  O -->|tak| E
  O -->|nie| T[Model odczytuje tekst strony]
  T --> E
  D --> E
  E --> F{Kod: czegoś brakuje?}
  F -->|tak| G[Pytanie do użytkownika o braki]
  G --> F
  F -->|nie| H[Użytkownik poprawia i zatwierdza]
  H --> I[Zapis w tabelach i embedding]
```

## Wdrożenie
Uruchomienie opisuje [wdrozenie.md](wdrozenie.md). Stronę można zainstalować na telefonie. Kopia bazy powstaje codziennie (ADR 0015).
```mermaid
flowchart LR
  U[Telefon lub przeglądarka: PWA] -->|HTTPS| R[Reverse proxy]
  U --> O[Dostawca tożsamości OIDC]
  subgraph VPS
    R --> S[Aplikacja Spring Boot]
    S --> D[(PostgreSQL + pgvector)]
  end
  S --> M[Model językowy: lokalnie Ollama, na serwerze Haiku]
  D -->|codziennie, zaszyfrowana, przez GitHub Actions| B[(Kopia bazy w Cloudflare R2)]
```

## Dlaczego tak
- **Filtr przed wyszukiwaniem.** Podobieństwo wektorowe nie rozumie negacji: "bez orzechów"
  może przybliżyć przepisy z orzechami. Alergeny są więc danymi strukturalnymi.
- **Wyszukiwanie hybrydowe.** Wektory łapią znaczenie ("coś lekkiego"), pełnotekstowe dokładne
  nazwy składników. Reciprocal Rank Fusion łączy rankingi bez strojenia skal wyników.
- **Reranking.** Tani retrieval zwraca szeroką listę, dokładniejszy model porządkuje jej czoło.
- **Walidacja.** Algorytm pilnuje ograniczeń i powtórzeń już przy układaniu planu. Po wygenerowaniu
  opisu kod sprawdza, czy odwołuje się on wyłącznie do ID przepisów z planu. Po wyczerpaniu prób
  system zwraca sam plan, bez opisu (propozycja).
- **Brak danych to poprawny wynik.** Gdy pasujących przepisów jest za mało, system to mówi.
- **Zużycie zakupów liczy kod (ADR 0002).** Modele językowe mylą się w rachunkach. Algorytm dobiera
  przepisy, porcje i liczbę opakowań tak, żeby wartość resztek była najmniejsza, i pilnuje
  różnorodności. Model opisuje gotowy plan i nie zmienia wyboru.
- **Najpierw jeden sklep.** Algorytm liczy plan osobno dla każdego sklepu i wybiera ten z mniejszą
  wartością resztek. Dopiero gdy żaden nie wystarcza, dzieli zakupy na dwa sklepy, z osobną listą
  dla każdego. Podział tylko z konieczności ustalił autor, sposób liczenia to propozycja.
- **Zatwierdzenie przepisu z pliku (propozycja).** Błąd odczytu może ukryć alergen albo zmienić ilość,
  więc nic nie trafia do bazy bez potwierdzenia. O brakach decyduje kod, nie model.
- **Przepis z linku (propozycja).** Wiele stron z przepisami ma dane w formacie schema.org/Recipe, które odczyta
  kod, bez modelu i bez zmyślania. Model czyta tekst strony dopiero, gdy ich brakuje. Adres podaje użytkownik, więc
  serwer pobiera tylko publiczne strony, z limitem czasu i rozmiaru, i nie łączy się z siecią wewnętrzną (SSRF),
  także po przekierowaniu. Treść strony to dane, nie polecenia. Przepis z linku widzi tylko użytkownik,
  który go dodał, i zapisujemy adres źródła. Strony wymagające logowania lub blokujące pobieranie nie zadziałają.
- **Pasujące posiłki są w danych.** Omlet pasuje na śniadanie i kolację, więc przepis ma listę posiłków.
  Reranker tylko porządkuje dania i nie powie, że któreś się nie nadaje. O miejscu dania w planie
  decyduje algorytm. Przy dodawaniu przepisu z pliku posiłki może zaproponować model,
  a zatwierdza je użytkownik (propozycja).
- **Dane użytkownika oddziela SQL.** Wyszukiwanie, plan, wymiana, opis i odczyt po ID zwracają tylko przepisy wspólne
  i własne użytkownika. Cudzy przepis zachowuje się jak nieistniejący (404), także dla administratora. Identyfikator
  użytkownika pochodzi z sesji i jest osobnym parametrem, a nie częścią filtra, który powstaje z parametrów adresu.
  Przepisy wspólne dodaje tylko import. Słownik składników jest wspólny, więc nazwę nowego składnika widzą wszyscy,
  ale alergeny, grupy i odmiany zmienia tylko administrator, bo błąd ukryłby alergen przed każdym.

## Spring AI 2.1: co jest, co piszemy
| Element | Źródło |
|---|---|
| Składanie RAG | `RetrievalAugmentationAdvisor` lub własny serwis (rozstrzygnąć w ADR) |
| Reranking | własny interfejs `RecipeReranker`; `d1:3b` przez Ollamę (`DecisionModel`, ocena 0-3) albo `polish-reranker-roberta-v3` na serwerze TEI; domyślnie wyłączony (ADR 0007). Gotowy `DecisionDocumentReranker` zna tylko pytania tak/nie i wymaga `spring-ai-rag` |
| Rozpoznawanie składników | `ChatClient` z `spring-ai-anthropic` za własnym interfejsem `IngredientRecognizer` (ADR 0005) |
| Embeddingi | `EmbeddingModel`, model `bge-m3` przez Ollamę |
| Baza wektorowa | własna tabela `recipe_embedding` i SQL zamiast `PgVectorStore` (ADR 0004) |
| Fuzja RRF | własna implementacja (`RankFusion`), włączana przez `mealplanner.search.mode: hybrid`: dokumentacja modułów wymienia tylko `ConcatenationDocumentJoiner` |
| Wyszukiwanie pełnotekstowe | własne zapytanie SQL, konfiguracja `polish` z PostgreSQL 19 (ADR 0006) |

## Model danych (szkic)
- `recipe` - id, tytuł, opis, kroki, czas, porcje, posiłki, do których pasuje (co najmniej jeden), klucz importu (NULL = dodany przez API), właściciel (NULL = wspólny),
  rdzenie słów do wyszukiwania pełnotekstowego, kuchnia, źródło, licencja
- `app_user` - dostawca i numer konta (razem unikalne), e-mail, czy potwierdzony, nazwa, status (oczekuje, zatwierdzone, odrzucone)
- `ingredient` - id, nazwa znormalizowana, alergeny (14 grup z rozporządzenia UE 1169/2011; NULL = nieznane),
  alergeny zależne od producenta (NULL = niesprawdzone),
  grupy: mięso, ryby, owoce morza, nabiał, sery, jajka, miód (NULL = nieznane), waga jednej sztuki w gramach (NULL = nieznana lub niepotrzebna),
  czy jest podstawowy (np. cebula, może powtarzać się w planie)
- `ingredient_alias` - odmiana lub synonim nazwy, składnik, model, który ją dodał (NULL = człowiek)
- `ingredient_recognition` - składnik, wynik agenta (ten sam, nowy, niepewny), wskazany składnik, model
- `recipe_ingredient` - przepis, pozycja, składnik, ilość, jednostka (gram, mililitr, sztuka)
- `recipe_embedding` - przepis, wektor, model, skrót tekstu, z którego powstał (NULL = do przeliczenia)
- `product` - składnik, sklep, nazwa, wielkość opakowania, jednostka, trwały czy nie, szacunek czy prawdziwy produkt,
  cena i data ceny (NULL = nieznana); źródłem jest `data/products.json`, import zastępuje całą tabelę
- `package_estimate` - składnik bez produktu w pliku, model, typowe opakowanie, jednostka, trwały czy nie (NULL = zwykły
  supermarket tego nie sprzedaje); widok `available_product` łączy go z `product` i pokazuje w obu sklepach
- `ingredient_nutrition` - składnik, energia, białko, tłuszcz, węglowodany bez błonnika i błonnik w 100 g, waga mililitra
  (NULL = niepotrzebna), osiem witamin i składników mineralnych (NULL = źródło nie podaje), źródło; pochodzi z `data/nutrition.json` albo, dla nowych składników, od modelu; import zastępuje wszystko oprócz szacunków składników spoza pliku
- osobna tabela przeliczników (szklanka, łyżka) dopiero, gdy będzie potrzebna, np. przy odczycie zdjęć (etap 7)
- `pantry_item` - użytkownik, składnik, ilość pozostała w spiżarni
- `user_preference` - użytkownik, liczba osób, cele w kcal kolejnych osób, dieta, wykluczenia, alergeny i data zgody na ich zapis (bez niej alergenów być nie może)
- `recipe_rating` - użytkownik, przepis i ocena na plus albo minus; znika razem z kontem albo przepisem
- `daily_usage` - użytkownik, rodzaj (zapytanie do AI, zapisany przepis), dzień i liczba użyć; nowy dzień nadpisuje poprzedni
- `recipe` dostaje właściciela; brak właściciela oznacza przepis wspólny

Jeden przepis = jeden dokument na start. Dzielenie na fragmenty tylko, jeśli pomiar pokaże zysk.
Alergen nieznany traktujemy jak obecny: taki przepis odpada, gdy użytkownik wyklucza ten alergen.
Alergen zależny od producenta (np. mleko w chlebie żytnim) nie odrzuca przepisu. Taki przepis jest za przepisami pewnymi,
więc trafia do wyniku tylko, gdy pewnych jest za mało, i ma ostrzeżenie z nazwą składnika. To samo dotyczy składnika,
którego nikt pod tym kątem nie sprawdził.
Dieta to zestaw wykluczonych grup: wegetariańska bez mięsa, ryb i owoców morza, wegańska bez wszystkich grup.
Składnik o nieznanych grupach odrzuca przepis, gdy wykluczono jakąkolwiek grupę. Podpuszczki w serach nie sprawdzamy.
Nieznana nazwa wykluczonego składnika to błąd 400, a nie ciche pominięcie.
Alergeny składników są w `data/ingredients.json`. Import dodaje brakujące składniki, uzupełnia tylko nieznane alergeny i nie zmienia ustawionych ręcznie.
Plik opisuje typowy skład, bez śladowych ilości ("może zawierać") i różnic między producentami.
Składnik, który przyszedł z przepisem, uzupełnia w tle model (ADR 0012): `estimated_by` to jego nazwa. Takie alergeny
nie są sprawdzone, więc danie bez wykrytego alergenu ma ostrzeżenie. Import zastępuje szacunki.
Potem agent składników (ADR 0005) sprawdza w tle, czy to inna nazwa znanego składnika. Kod łączy je tylko, gdy alergeny
i grupy z szacunku są takie same jak u znanego. Przy innych albo przy niepewnej odpowiedzi składnik zostaje osobny.
Wykrywanie alergenów nie daje gwarancji i interfejs ma o tym informować.

## Układanie planu
Moduł `planning` dostaje przepisy po twardych filtrach i produkty (po jednym na składnik), a zwraca przepisy, zakupy i resztki
(ADR 0008). Reguły:
- przepis występuje w planie najwyżej raz
- ten sam składnik jest najwyżej w jednym posiłku dziennie i w dwóch na każde rozpoczęte 3 dni;
  nie dotyczy to produktów trwałych i składników podstawowych (`staple`: cebula, czosnek, masło, mleko, pieczywo, bułka tarta)
- składnik, którego nie sprzeda żaden sklep albo którego ilości nie da się przeliczyć na opakowania, nie odrzuca przepisu.
  Trafia do `buyElsewhere` z ilością z przepisu, pomniejszoną o zapasy w tej samej jednostce, a na stronie do części „Kup
  samodzielnie”. Każdy kosztuje tyle, co 1 opakowanie resztek (`elsewhere-cost`)
- przepis odpada, gdy składnik ma tylko drugi sklep, a plan powstaje z jednego; wody się nie kupuje
- resztek i powtórzeń składników spoza katalogu nie liczymy, bo nie znamy ich opakowań ani trwałości
- produkty trwałe trafiają na listę zakupów, ale nie do resztek
- zapasy z domu (`pantry` w prośbie) są zużywane przed zakupami; niezużyte nietrwałe liczą się jako resztki, więc plan
  chętniej po nie sięga, ale nie zawsze, bo liczy się też dopasowanie do zapytania
- składnik, który ma tylko drugi sklep, wyklucza przepis także wtedy, gdy jest w domu
- przepis z ostrzeżeniem o alergenie wchodzi do planu tylko, gdy bez niego planu nie da się ułożyć
- częstsze użycie składnika to ostateczność, gdy nie pomogły dwa sklepy, dania z ostrzeżeniem ani ocenione na minus.
  Plan powtarza wtedy jak najmniej składników i wymienia je w `repeatedIngredients`, a strona je pokazuje
- gdy nie da się ułożyć planu bez powtórzonego przepisu, wynik jest pusty

`POST /api/plans` pobiera z wyszukiwania po 20 przepisów na każdy posiłek, układa plan osobno dla każdego sklepu
i wybiera ten z mniejszą liczbą ostrzeżeń, a potem z mniejszą sumą resztek i niedopasowania. Samo ułożenie planu niczego nie zapisuje.
Gdy żaden sklep nie wystarcza na plan bez powtórzonych składników, próbuje dwóch: jeden jest główny, a z drugiego są tylko produkty, których w głównym
nie ma, i każdy z nich ma karę, więc jest ich jak najmniej. Oba sklepy są próbowane jako główny. Odpowiedź podaje wtedy
`secondStore`, a każdy produkt ma swój sklep. Plan z jednego sklepu wygrywa także, gdy ma ostrzeżenie o alergenie,
którego nie miałby plan z dwóch. Gdy planu nie ma, odpowiedź to 422 z liczbą znalezionych przepisów. Nieznane pole w żądaniu to błąd 400,
żeby literówka w nazwie filtra nie wyłączyła wykluczenia.
Odpowiedź zawiera listę zakupów (`shoppingList`), nietrwałe resztki (`leftovers`) i produkty trwałe (`pantry`). Obie listy
mają tę samą postać co zapasy w prośbie, więc można je podać w następnej. Zapasów jeszcze nie zapisujemy w bazie.
Każde miejsce niżej w wynikach wyszukiwania kosztuje tyle, co 0,2 opakowania resztek (`position-cost`), więc plan godzi
małe resztki z dopasowaniem do zapytania. Liczy się miejsce, a nie punkty, bo ich skala zależy od rodzaju wyszukiwania.
Danie ocenione na plus ma premię wartą 1 opakowanie resztek (`liked-bonus`). Danie z minusem trafia do planu tylko
z konieczności, ale drugi sklep, ostrzeżenie o alergenie i złamana różnorodność są gorsze. Ocena działa po twardych filtrach,
a danie spoza wyników wyszukiwania nie trafi do planu nawet z plusem.
Danie dodane przez użytkownika ma taką samą premię (`own-bonus`), która sumuje się z plusem. Pole `onlyOwnRecipes` w prośbie
zostawia tylko jego przepisy. To warunek w SQL, więc obowiązuje też przy wymianie. Gdy przepisów jest za mało, odpowiedź to 422,
a wspólne dania nie uzupełniają planu.

### Lista zakupów w PDF
`POST /api/plans/shopping-list/pdf` dostaje tytuł i sekcje z gotowymi tekstami, takimi jak na stronie, więc działa też dla planu, którego nikt nie zapisał.
Zwraca dokument A4 z kratką przy każdej pozycji. Rysuje go `ShoppingPdf` biblioteką PDFBox, tą samą, która czyta PDF-y z przepisami,
i jej czcionką Liberation Sans, bo standardowe czcionki PDF nie mają polskich liter. Znak spoza czcionki, np. emoji, zamienia się
na znak zapytania. Rozmiar listy jest ograniczony, a pliku nie zapisujemy.

### Wymiana posiłku
`POST /api/plans/swaps` dostaje prośbę, główny sklep, wszystkie posiłki i miejsce do zmiany, bo plan nie musi być zapisany.
- przepisy są wyszukiwane od nowa z tymi samymi filtrami, więc nowy spełnia ograniczenia, a zostawione są sprawdzane;
  gdy któryś nie pasuje do prośby, odpowiedź to 409
- pozostałe miejsca mają po jednym przepisie, więc algorytm sprawdza wszystkie możliwości dla zmienianego
- główny sklep zostaje; drugi dochodzi tylko z konieczności
- wymieniany przepis i te z `rejectedRecipeIds` nie są proponowane

Plan podaje też `sharedProducts`: nietrwałe produkty użyte w kilku daniach. Wylicza je kod, a nie model.

### Ulubione plany
`PUT /api/saved-plans/{id}` zapisuje pełną kopię planu, a strona nadaje `id` (ADR 0013). Ten sam `id` zastępuje plan.
- cudzy plan daje taką samą odpowiedź jak nieistniejący, a wszystkie znikają razem z kontem
- bez zgody na zapis alergenów `warnings` każdego dania to `null`; wycofanie zgody czyści też plany zapisane wcześniej
- limit to 50 planów na osobę (409) i milion znaków na plan (413)

### Wartości odżywcze
Danie o nieznanych wartościach zostaje przy zwykłej porcji, a planer przyjmuje, że dokładnie wypełnia cel swojego posiłku.
Liczenie go jako zero ukrywałoby takie dania i zawyżało porcje pozostałych. Suma dnia pozostaje wtedy nieznana.
Kod liczy je z surowych składników przepisu i dzieli przez liczbę porcji. Plan podaje `nutrition`: wartości każdego posiłku
i sumę dnia dla każdej osoby, z uwzględnieniem wielkości jej porcji. To szacunek, a nie porada dietetyczna.
- gdy brakuje wartości lub wagi choć jednego składnika, suma to `null`, a `missingIngredients` podaje jego nazwę
- sumujemy wartości przed zaokrągleniem, więc suma dnia może się minimalnie różnić od sumy pokazanych posiłków

Przy dniu plan podaje też `micronutrients`: wapń, żelazo, magnez, potas, witaminę C, foliany, witaminy B12 i D dla każdej osoby.
- to tylko informacja: nie zmienia wyboru dań, porcji ani zakupów, a strona pokazuje procent bez oceny
- `dailyIntake` to referencyjna wartość spożycia dla dorosłych (rozporządzenie UE 1169/2011, załącznik XIII), zawsze na cały dzień
- brak wartości nie ukrywa sumy, bo te dane mają luki; `missingIngredients` podaje składniki bez wartości, a strona pisze „co najmniej”
- gotowanie zmniejsza zwłaszcza ilość witaminy C i folianów, a tego nie liczymy

Prośba może zawierać `targets`, czyli cel dzienny każdej osoby: energię oraz minimum białka i błonnika. Bez nich plan się nie
zmienia. Wszyscy jedzą te same dania, ale każdy swoją porcję, a osoba bez celu (`null`) zwykłą.
- pominięte białko to 50 g na 2000 kcal (rozporządzenie UE 1169/2011), a błonnik 25 g (EFSA, 2010)
- posiłki mają stały udział w celu: śniadanie 25%, obiad 40%, kolacja 35%, a z przekąską 25%, 35%, 10%
  (przekąska) i 30%; to założenie projektu
- porcja każdego przepisu dopasowuje się do energii swojego posiłku, od 0,75 do 2 zwykłych, co 0,05;
  zakupy, resztki i wartości odżywcze już to uwzględniają, a plan podaje porcje osób jako `portions`
- odchylenie dnia (energia w obie strony, brak białka i błonnika), średnio na osobę, to koszt obok resztek i dopasowania
  (`mealplanner.planning.nutrition-cost`); twarde ograniczenia nadal są ważniejsze

## Odczyt prośby
`POST /api/plan-requests` zamienia zdanie na pola prośby o plan. Nic jeszcze nie planuje: użytkownik najpierw widzi,
jak został zrozumiany, a potem te same pola trafiają do `POST /api/plans`.
1. Lokalny model (`spring.ai.ollama.chat.model`) odczytuje dni, osoby, posiłki, czas, dietę i ochotę na dania.
   Wykluczenia tylko przepisuje słowami użytkownika. Może odpowiedzieć „nie podano”, więc nie musi zgadywać.
2. Kod zamienia wykluczenia na alergeny i grupy (słownik `FoodTerm`) albo składniki i odmiany nazw z bazy.
   Słowa porównuje po rdzeniu (`PolishWords`), bo stemmer PostgreSQL nie łączy np. „koperek” i „koperku”.
3. Kod pyta, zamiast zgadywać, gdy: brakuje dni lub osób, wykluczenia nie zna, wykluczenia nie ma w zdaniu
   albo zdanie wspomina alergen, grupę lub dietę, a model je pominął.
4. Cele w kcal odczytuje kod (`EnergyTargets`), bez modelu. Jedna liczba dotyczy każdej osoby, a tyle liczb, ile osób, to
   cele kolejnych. Gdy liczb jest inaczej, są spoza 1000-5000 albo któraś nie ma jednostki, kod pyta.
5. Przekąskę odczytuje kod (`RequestedMeals`): „przekąska”, „podwieczorek”, „drugie śniadanie” albo „4 posiłki”.
   Bez tych słów plan ma śniadanie, obiad i kolację. Gdy podana liczba posiłków nie zgadza się z odczytanymi, kod pyta.

Pominięcie pojedynczego składnika, który nie jest alergenem, nie budzi pytania. Widać je tylko w odczytanej prośbie.

## Odczyt przepisu z tekstu
`POST /api/recipe-drafts` zamienia tekst (do 4000 znaków) na szkic: pola przepisu i pytania. Niczego nie zapisuje.
1. Model przepisuje fragmenty tekstu: tytuł, czas, porcje, składniki z ilościami i przygotowanie. Niczego nie przelicza.
   Sam proponuje posiłki, do których danie pasuje, oraz szacuje czas, porcje i ilości.
2. Kod sprawdza, czy czas i porcje są w tekście, a ilość stoi przy nazwie składnika (`SourceText`). Czego nie znajdzie,
   tego nie przyjmuje. Brakujący czas i porcje zastępuje szacunkiem modelu, a w szkicu wymienia je w `estimated`.
   Szacunek poza zakresem (do 24 godzin, do 20 porcji) odrzuca i wtedy pyta.
3. Kod zamienia słowa na liczby i jednostki (`Numbers`, `Quantity`). Łyżkę liczy jako 15 ml, łyżeczkę 5 ml, szklankę
   250 ml, szczyptę 1 g, a ząbek czosnku 4 g. Z zakresu bierze środek, a sztuki zaokrągla w górę
   od połowy: „4-6” to 5 sztuk. Zakresu szerszego niż trzykrotność nie przyjmuje. Taka ilość ma oznaczenie `estimated`, żeby użytkownik mógł ją sprawdzić.
4. Gdy kod nie umie przeliczyć miary („słoik”, „do smaku”) albo ilości brakuje, bierze szacunek modelu i oznacza go
   `estimatedByModel`. Powyżej 5 kg lub 50 sztuk kod go odrzuca i pyta.
5. Kod pyta o pozostałe braki i o znane z bazy składniki, które są
   w tekście, a model je pominął. Pyta też, gdy przygotowanie różni się od tekstu.
6. Składników spoza bazy pilnuje osobno: gdy krótki wiersz ma ilość z miarą („200 g kraba”), a żadna odczytana nazwa nie
   ma w nim wszystkich swoich słów, pyta o ten wiersz.

Tekst przepisu jest obcy i może zawierać polecenie dla modelu. Model dostaje zakaz ich wykonywania, a kontrole 2, 5 i 6
działają także wtedy, gdy go nie posłucha. `RecipePage` pomija tekst ukryty stylem w HTML, np. `display:none`. Nazwa
składnika ma najwyżej 100 znaków, bo trafia do modelu, który szacuje alergeny.
Kod nie wykryje tekstu ukrytego klasą CSS, niewidocznego w PDF-ie ani pominiętego składnika bez miary i spoza bazy.

Nazwę składnika kod zamienia na nazwę ze słownika, gdy ma te same rdzenie słów („piersi z kurczaka” to „pierś z kurczaka”).
Bez tego zapis utworzyłby nowy składnik, bez produktu i alergenów. Gdy pasuje kilka nazw albo żadna, zostaje nazwa z przepisu.

Zapisany przepis nie pamięta, że czas był szacunkiem, więc limit czasu w planie traktuje go jak każdy inny.
Kontrola nie zauważy ilości zamienionych między sąsiednimi składnikami ani czasu jednej czynności podanego jako czas całości.

`POST /api/recipe-drafts/from-link` robi to samo ze stroną spod linku:
1. `PageFetcher` pobiera stronę. Tylko https i port 443, najwyżej 3 MB, 15 sekund i 5 przekierowań. Przed każdym
   połączeniem sprawdza, czy adres jest publiczny, żeby link nie sięgnął do bazy ani innych usług na serwerze.
   Powód niepowodzenia jest tylko w logach.
2. `RecipePage` szuka danych schema.org/Recipe (JSON-LD). Gdy ich nie ma, bierze treść strony bez menu, komentarzy
   i odnośników, a na długiej stronie zaczyna przy składnikach. Do czytania HTML służy biblioteka jsoup.
3. W obu przypadkach powstaje tekst, który przechodzi tę samą drogę co wklejony. Dane schema.org też, bo składnik
   jest tam jednym napisem, np. „400 g mąki pszennej”.

`POST /api/recipe-drafts/from-file` robi to samo ze zdjęciem (JPEG, PNG) lub PDF-em, najwyżej 10 MB. Pliku nie zapisuje:
1. Rodzaj pliku rozpoznaje po treści, a nie po nazwie. Odrzuca obraz powyżej 50 milionów pikseli, zanim go rozpakuje.
2. Z PDF-a z tekstem (`PdfFile`, biblioteka PDFBox) bierze tekst z pierwszych 10 stron, bez modelu. PDF bez tekstu to skan,
   więc zamienia na obrazy jego pierwsze 3 strony.
3. Zdjęcie (`ImageFile`) obraca według danych aparatu, zmniejsza do 2000 pikseli i zapisuje od nowa. Do dostawcy modelu nie
   trafia więc miejsce zrobienia zdjęcia.
4. Model tylko przepisuje tekst z obrazu, a nieczytelne miejsca oznacza. Dalej jest ta sama droga co dla tekstu, więc kod
   nadal sprawdza, czy wartości są w tekście. Koszt to jedno wywołanie modelu więcej.
5. Odpowiedź to lista szkiców, bo na jednym zdjęciu bywa kilka przepisów (najwyżej 5). Model oddziela je linią `=====`.
   Przepis bez nazwy, składników lub przygotowania kod pomija, gdy obok jest pełny, i mówi o tym w pytaniach.
   Z PDF-a z tekstem powstaje zawsze jeden szkic.

Kod nie wykryje, że model źle przeczytał obraz, bo sprawdza odczyt z tekstem, który przepisał model. Dlatego szkic
z obrazu zawsze ma na początku prośbę o porównanie ze zdjęciem (`SOURCE`).

## Strona
Pliki `index.html`, `app.css` i `app.js` w `src/main/resources/static`, które podaje sama aplikacja. Bez bibliotek
i osobnego budowania.
- prowadzi przez trzy kroki: prośba, sprawdzenie, plan; osobne widoki to ulubione plany, preferencje i konta
- każdy widok ma własny adres (`#plan`), więc działa przycisk „Wstecz”, a krok bez danych nie jest odnośnikiem
- zwinięta część formularza nadal pokazuje dietę i wykluczenia, żeby nie przeoczyć alergenu
- „Dodaj przepis” przyjmuje zdjęcie, PDF, link albo tekst i pokazuje szkic do poprawienia obok zdjęcia. Puste pola są
  wyróżnione, szacunki mają podpis „Szacunek AI”, a zgodność z oryginałem trzeba potwierdzić. Dopiero przycisk „Zapisz przepis” wysyła go do bazy
- zdjęcie w innym formacie niż JPEG i PNG albo za duże przeglądarka zamienia na JPEG, jeśli potrafi je otworzyć. HEIC
  z iPhone'a otwiera Safari, a serwer go nie czyta, bo wymagałoby to osobnej biblioteki
- korzysta tylko z API: `recipe-drafts`, `recipes`, `ingredients`, `plan-requests`, `plans`, `plans/swaps`, `saved-plans`, `ratings`, `preferences`, `account`, a u administratora także `admin/accounts`
- plan powstaje dopiero po potwierdzeniu odczytanej prośby; pytania o wykluczenia i dietę trzeba osobno potwierdzić
- teksty wstawia przez `textContent`, więc treść przepisu nie uruchomi kodu na stronie
- nowy plan znika po odświeżeniu, chyba że trafi do ulubionych; każda prośba jest czytana osobno
- serduszko zapisuje i usuwa plan od razu, bez pytania. Usunięty zostaje na liście do wyjścia z widoku, więc pomyłkę cofa
  drugie dotknięcie. Wymiana dania zmienia też zapisany plan
- ulubiony plan ma własny adres (`#ulubiony/<id>`), więc wraca po odświeżeniu, np. gdy telefon wyłączył stronę w sklepie
- wymaga zalogowania i konta zatwierdzonego przez administratora; pilnuje tego serwer (ADR 0009, `logowanie.md`)

## Opis planu
`POST /api/plan-descriptions` dostaje dni, posiłki i id przepisów, a resztę bierze z bazy. Działa osobno od planu,
żeby plan nie czekał na model i powstawał także bez niego.
1. Kod wylicza, które nietrwałe produkty łączą kilka dań. Model tylko układa z tego od 2 do 4 zdań i podaje id dań.
2. Kod odrzuca opis, gdy zdanie: wskazuje danie spoza planu, nazywa danie bez podania jego id, wymienia składnik,
   którego nie ma w każdym wskazanym daniu, zawiera cyfry albo mówi o zdrowiu lub alergiach.
3. Po błędzie model próbuje jeszcze raz, z listą błędów. Po drugim błędzie odpowiedź nie ma zdań.

Kontrola porównuje rdzenie słów, więc nie rozpozna mocno zmienionej nazwy dania i nie ocenia stylu.

## Awaria modeli wyszukiwania
Dotyczy planu, wymiany dania i wyszukiwania. Wyłącza to `mealplanner.search.fallback: false`, np. w pomiarach.
- **model embeddingów (Ollama):** po błędzie albo 10 sekundach kod szuka po słowach. Za trafieniami dokłada pozostałe
  przepisy, które spełniają filtr, bo inaczej prośba bez pasujących słów nie dałaby planu
- **reranker:** po błędzie albo 15 sekundach zostaje kolejność z wyszukiwania
- twarde ograniczenia sprawdza ten sam filtr SQL co zwykle
- plan pyta o embedding raz, a nie osobno dla każdego posiłku, więc na awarię czeka się najwyżej raz
- użytkownik nie widzi, że plan powstał w ten sposób; w logach jest ostrzeżenie

Zapis przepisu nadal wymaga embeddingu, a odczyt prośby i przepisu modelu językowego. Wtedy odpowiedź to 503.

## Dzienne limity
Każde konto ma 50 zapytań do AI (odczyt przepisu, odczyt prośby, opis planu) i 20 zapisanych przepisów dziennie
(`mealplanner.daily-limits`). Po przekroczeniu serwer odpowiada 429, zanim zapyta model. Dzień zmienia się o północy w Polsce.
- licznik jest w bazie, więc przetrwa wdrożenie; sprawdza go i zwiększa jedno polecenie SQL, więc żądania naraz go nie ominą
- nieudane zapytanie do AI też się liczy, bo mogło kosztować; nieudany zapis przepisu nie
- przepis ma najwyżej 50 składników, bo o każdą nową nazwę płatne modele pytamy osobno
- jedno zapytanie to nie zawsze jedno wywołanie modelu: plik z kilkoma przepisami to najwyżej 6, a opis planu 2

## Moduły
`ingestion`, `catalog`, `retrieval`, `interpretation`, `extraction`, `estimation`, `planning`, `description`, `text`, `evaluation`, `api`

## Obserwowalność
Tabela `model_call` ma wiersz na każde wywołanie modelu językowego: cel (`ModelTask`), model, czas, tokeny, szacowany koszt
i powód niepowodzenia. Nie ma w niej użytkownika ani treści. Wiersze starsze niż 90 dni usuwa następny zapis.
- Spring AI zgłasza początek i koniec wywołania przez Micrometer, a `ModelCallRecorder` je zapisuje. Cel jedzie w metadanych
  wiadomości i nie trafia do dostawcy.
- zapis ma osobną transakcję, a jego błąd trafia tylko do logów, więc nie przerywa odpowiedzi
- koszt liczy się z cen w `mealplanner.model-prices` w chwili wywołania; zmiana ceny nie zmienia historii
- nieudane to także odpowiedź ucięta i odmowa modelu; odpowiedź kompletna, którą odrzucił dopiero nasz kod, liczy się jako udana
- ponowienia wewnątrz biblioteki dostawcy są jednym wywołaniem
- wyszukiwanie (embeddingi) i reranker nie są zapisywane, bo działają lokalnie i nic nie kosztują

Administrator widzi podsumowanie na ekranie „Zużycie AI” (`GET /api/admin/model-usage?days=7`). Alerty należą do etapu 10.
Nie używamy Prometheusa z Grafaną ani OpenTelemetry, bo dla jednej aplikacji to dodatkowe usługi do utrzymania.
