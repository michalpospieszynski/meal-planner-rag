# Dziennik projektu

Pamięć między sesjami: co ustalono, gdzie jesteśmy, co dalej. Najnowszy wpis na górze.

## 2027-01-01: krok 10.4a, kopie bazy

### Ustalone z autorem
- codzienna zaszyfrowana kopia w Cloudflare R2, przechowywana 30 dni (ADR 0015)

### Zrobione
- workflow Backup i skrypty `deploy/backup.sh` i `deploy/restore.sh`; połączenie SSH wspólne z wdrożeniem
- próba na lokalnym zastępstwie serwera: odtworzona baza ma te same liczby wierszy, a aplikacja układa na niej plany;
  zmieniona kopia i pusta baza kończą się błędem
- krok 13.2 wdrożony; na serwerze ilości 5 składników nie przeliczają się na opakowania, lokalnie tego nie było

### Otwarte
- wysyłka do R2 i działanie na serwerze sprawdzi dopiero pierwsze uruchomienie

### Następny krok
Autor przygotowuje klucze, bucket i wartości w GitHubie (`wdrozenie.md`), potem pierwsze uruchomienie i krok 10.4b.

## 2027-01-01: krok 13.2, opakowania nowych składników

### Ustalone z autorem
- opakowania składników spoza katalogu szacuje model na serwerze, a nie ręcznie pisana lista
- po tym kroku: kopie zapasowe bazy

### Zrobione
- zadanie w tle pyta Haiku o typowe opakowanie, trwałość i to, czy supermarket to sprzedaje (uzupełnienie ADR 0012)
- ilości w mililitrach przeliczają się na gramy i sztuki, gdy znana jest waga mililitra
- pomiar w `ewaluacja.md`; plany na zbiorze testowym bez zmian

### Otwarte
- listy zakupów są dłuższe, bo obejmują przyprawy, które zwykle są w domu

### Następny krok
Kopie bazy poza serwerem i próbne odtworzenie (z etapu 10), najpierw propozycja.

## 2027-01-01: wdrożenie wspólnych przepisów, log bez nazw

### Ustalone z autorem
- publiczny log wdrożenia nie pokazuje nazw z pliku ze wspólnymi przepisami; log pierwszego wdrożenia usunięty

### Zrobione
- kroki 13.1 i 13.1b wdrożone, import na serwerze bez pominiętych przepisów
- import podaje w logu liczby, a nazwy tylko na poziomie `debug`

### Otwarte
- sprawdzenie planów na serwerze po zalogowaniu i tego, czy nowe składniki mają już alergeny

### Następny krok
Wybiera autor: 13.2 (produkty) albo 13.3 (druga opinia o alergenach).

## 2027-01-01: krok 13.1b, plan zamiast odmowy

### Ustalone z autorem
- gdy planu nie da się ułożyć inaczej, aplikacja łamie regułę różnorodności zamiast odmawiać; jajka mogą się powtarzać.
  To zmienia ustalenie z kroku 5.2. Alergeny, czas i zakaz powtarzania przepisu zostają

### Zrobione
- powtórzony składnik to najwyższa kara w algorytmie, a plan i strona wymieniają takie składniki
- pomiar w `ewaluacja.md`: plany, które się udawały, zostają takie same

### Do potwierdzenia przez autora (krok 13.1b)
- jajka powtarzają się tylko z konieczności. Całkowite zwolnienie ich z reguły dawało nawet 7 dań z jajkiem na 9

### Następny krok
Plik z przepisami na serwerze, potem wdrożenie.

## 2027-01-01: krok 13.1, wspólne przepisy serwera poza repozytorium

### Ustalone z autorem
- niesprawdzone przepisy od Claude znikają z serwera, a w repozytorium zostają jako zbiór testowy
- wspólne przepisy serwera są w osobnym pliku na serwerze, poza repozytorium (ADR 0014)

### Zrobione
- wdrożenie wczytuje `private/recipes.json` i bez niego się zatrzymuje
- import usuwa wspólne przepisy, których nie ma w pliku; błędny plik niczego nie usuwa

### Następny krok
Plik z przepisami na serwerze, potem wdrożenie.

## 2027-01-01: propozycja wspólnej bazy, krok 10.3b odłożony

### Ustalone z autorem
- przegląd ustawień serwera (10.3b) później; gotowe polecenie jest w `wdrozenie.md`, jeszcze go nie uruchomiono
- następny temat: wspólna baza alergenów, składników i dobrze ocenianych przepisów

### Propozycja, jeszcze nieprzyjęta
- `baza-wspolna.md`: źródła, licencje, warianty i kroki; polecany wariant to e-booki NFZ, a potem uzupełnianie luk
- polskiego zbioru przepisów z ocenami, który wolno wykorzystać, nie znaleziono; oceny musiałyby być własne

### Następny krok
Decyzja autora o wariancie.

## 2027-01-01: krok 11.3c, publiczne repozytorium

### Zrobione
- ulubione plany (12.1 i 12.2) wdrożone; to pierwsze wdrożenie z adresem administratora w sekrecie, w logu go nie widać
- repozytorium jest publiczne. Przed zmianą historia, logi CI, log wdrożenia i opisy PR przeszukane prostymi wzorcami:
  bez kluczy i haseł. Log wdrożenia pokazuje adres serwera, port SSH i nazwę użytkownika; sam adres jest też w DNS
- projekt opisany po polsku i angielsku na mpospieszynski.pl, wyróżniony między projektami komercyjnymi a grami

### Otwarte
- próba ulubionych planów na telefonie autora
- kopie bazy (10.1), alerty (10.2) i przegląd ustawień serwera (10.3b)

### Następny krok
Wybiera autor.

## 2027-01-01: krok 12.2, ulubione plany na stronie

### Zrobione
- serduszko „Zapisz plan”, zakładka „Ulubione” i plan pod własnym adresem; polityka prywatności opisuje zapis planów
- próba w Chrome na komputerze w szerokości telefonu i komputera: zapis, wymiana po zapisie, odświeżenie, PDF,
  usunięcie z przywróceniem, odmowa serwera. Prawdziwego telefonu w niej nie było

### Ograniczenia
- w planie otwartym z ulubionych nie da się wymienić dania, a strona wymaga internetu także przy gotowaniu
- przywrócony plan ma nową datę zapisu

### Następny krok
Wdrożenie razem z 12.1 i próba na telefonie autora, potem 11.3c.
## 2027-01-01: krok 12.1, ulubione plany w bazie i API

### Ustalone z autorem
- użytkownik zapisuje plan jako ulubiony jednym dotknięciem i wraca do niego w osobnej zakładce
- zapisujemy pełną kopię planu, najwyżej 50 na osobę; ostrzeżenia o alergenach tylko za zgodą z preferencji
- repozytorium zostanie upublicznione dopiero po tej funkcji

### Zrobione
- tabela `saved_plan` i `/api/saved-plans` (ADR 0013); wyszukiwanie, algorytm i prompty bez zmian, więc bez ewaluacji

### Następny krok
12.2: strona i polityka prywatności. Do tego czasu 12.1 nie wdrażać osobno, bo polityka mówi, że planów nie zapisujemy.

## 2027-01-01: krok 11.3b, licencja

### Ustalone z autorem
- kod na licencji MIT; `products.json` i `nutrition.json` zostają na ODbL

### Zrobione
- sekret `MEALPLANNER_ADMIN_EMAIL` zastąpił zmienną w środowisku `production`; wdrożenia z nim jeszcze nie było
- usunięte 26 przebiegów wdrożeń, w których logach był adres administratora

### Otwarte pytania
- kiedy upublicznić repozytorium

### Następny krok
11.3c, gdy autor wybierze termin.

## 2027-01-01: krok 11.3a, przygotowanie do upublicznienia

### Zrobione
- świeża kopia z pustą bazą uruchomiona według README, bez klucza API: import, plan i odczyt przepisu na lokalnym modelu, ewaluacja
- przegląd całej historii gita i opisów PR prostymi wzorcami: bez kluczy, haseł i adresu serwera
- adres administratora jest sekretem GitHuba, więc nowe logi wdrożeń go nie pokażą

### Przed następnym wdrożeniem
- dodać sekret `MEALPLANNER_ADMIN_EMAIL` w środowisku `production`; bez niego wdrożenie zatrzyma się przed zmianą na serwerze

### Otwarte pytania
- licencja kodu
- usunięcie starych logów wdrożeń, w których widać adres administratora
- kiedy upublicznić repozytorium

### Następny krok
11.3b, po decyzjach autora.

## 2027-01-01: krok 11.2, nagranie

### Zrobione
- `docs/images/demo.gif`: 25 sekund, dane testowe, podpisy po angielsku; zastępuje zrzut ekranu w README

### Następny krok
11.3: uruchomienie od zera według README, licencja i porządki przed upublicznieniem.

## 2027-01-01: krok 11.1, README

### Ustalone z autorem
- etap 11 zaczyna się, choć etap 10 jest otwarty: brakuje kopii bazy, alertów i przeglądu serwera
- README po angielsku, dokumentacja i ADR po polsku

### Zrobione
- README od nowa: działanie, diagram, decyzje, wyniki i ograniczenia; opis API przeniesiony do `docs/api.md`

### Przed upublicznieniem (krok 11.3)
- adres administratora jest w logach wdrożeń w GitHub Actions, a kod nie ma licencji

### Następny krok
11.2: krótkie nagranie.

## 2027-01-01: krok 10.3a, nagłówek ochronny

### Ustalone z autorem
- kopie bazy i alerty odłożone; do czasu kopii awaria serwera oznacza utratę danych użytkowników

### Zrobione
- `Content-Security-Policy`: przeglądarka uruchamia tylko skrypty z naszego adresu
- przegląd z zewnątrz: z 14 sprawdzonych portów odpowiadają 22, 80 i 443, działa tylko TLS 1.2 i 1.3

### Następny krok
Przegląd ustawień serwera na podstawie wyniku polecenia, które uruchamia autor.

## 2027-01-01: krok 9.4, zużycie AI

### Ustalone z autorem
- wywołania modeli w tabeli i na ekranie administratora, zamiast Prometheusa z Grafaną; bez zapisu kandydatów rerankera
- bez użytkownika i treści, historia 90 dni

### Zrobione
- V25 `model_call`, ekran „Zużycie AI” w widoku Konta: koszt, czas i błędy z podziałem na cele za dziś, 7 i 30 dni
- próba na prawdziwych modelach: odczyt tekstu, zdjęcia i prośby (Haiku), łączenie nazw (Opus) i zły klucz zapisały się

### Następny krok
Etap 10: kopie bazy poza serwerem, monitoring i alerty.

## 2027-01-01: krok 9.3, ukryte polecenia w przepisie

### Zrobione
- 22 ataki na odczyt przepisu; przed zmianą 5 z 88 prób po cichu ukryło alergen, po zmianie 0 z 88 (`ewaluacja.md`)
- kod pyta o wiersz z ilością, którego nie ma na liście składników; strona bez tekstu ukrytego stylem; nazwa składnika
  do 100 znaków; model ma pomijać zdania skierowane do programu

### Otwarte
- niewidoczny tekst w PDF-ie i ukryty klasą CSS nadal trafia do modelu; chroni przed nim to samo, co przy zwykłym tekście

### Następny krok
9.4, metryki kosztu, czasu i błędów modelu.

## 2026-12-31: krok 9.2, plan mimo awarii

### Zrobione
- bez Ollamy szukamy po słowach, bez rerankera zostaje kolejność z wyszukiwania; pomiar w `ewaluacja.md`
- kryterium etapu 9 spełnione dla rerankera, potwierdza je `RecipeSearchFallbackTests`

### Otwarte
- propozycja: przycisk „Wypełnij ręcznie”, żeby dało się zacząć plan bez modelu językowego albo po wykorzystaniu limitu

### Następny krok
9.3, testy na prompt injection.

## 2026-12-31: krok 9.1, dzienne limity

### Ustalone z autorem
- etap 9 przed kopiami bazy z etapu 10; kroki 9.1-9.4 w `plan.md`
- 50 zapytań do AI i 20 zapisanych przepisów dziennie na osobę, także dla administratora

### Zrobione
- licznik w bazie (V24), odpowiedź 429 i komunikaty na stronie; przepis ma najwyżej 50 składników

### Otwarte
- po wykorzystaniu limitu nie da się zacząć nowej prośby, bo formularz pojawia się dopiero po jej odczytaniu; odczytaną
  wcześniej można nadal zmieniać. Dotyczy to też awarii modelu, więc do rozważenia w 9.2

### Następny krok
9.2, po scaleniu 9.1.

## 2026-12-31: krok 8.3 zamknięty, etap 8 ukończony

### Ustalone z autorem
- autor sprawdził na swoim telefonie listę z kroku 8.3 i potwierdził, że wszystko działa: zdjęcie przepisu z szacunkami
  i zapis, plan z wymianą i oceną, PDF, preferencje i logowanie

### Zrobione
- PR 77 wdrożony
- kryterium etapu 8 spełnione: plan i dodanie przepisu działają na prawdziwym telefonie

### Otwarte
- iPhone nie był sprawdzany, a dodawania przepisu z pliku PDF nie było na liście próby

### Następny krok
Etap 9, jakość produkcyjna. Najpierw propozycja podziału na kroki i zgoda autora.

## 2026-12-31: krok 8.7, szacowanie ilości

### Ustalone z autorem
- „1 słoik”, „do smaku” i brak ilości też szacuje model, z oznaczeniem „Szacunek AI”

### Zrobione
- szacunek zastępuje tylko to, czego kod nie przeliczy; pomiar w `ewaluacja.md`
- PR 76 wdrożony z włączonym agentem składników

## 2026-12-31: krok 8.6, łączenie nazw składników w tle

### Ustalone z autorem
- nowe nazwy znanych składników łączy model, bez pracy ludzi

### Zrobione
- agent z kroku 2.4 działa w tle po szacowaniu; połączenie wymaga tych samych alergenów i grup w szacunku
- pomiar Haiku: 1-4 błędne połączenia na 280 nazw, więc zostaje Opus
- pomiar Opusa na 141 nowych nazwach z całym słownikiem: 0 błędnych połączeń, odmiany 64/65, koszt 1,17 USD
- PR 75 wdrożony

### Otwarte
- „ziarenka wanilii” nie dostały szacunku, próby są powtarzane

## 2026-12-31: krok 8.5, szacowanie braków w przepisie

### Ustalone z autorem
- czas i porcje, których nie ma w przepisie, szacuje model, a „4-6” cebul to 5 sztuk; szacunki są oznaczone

### Zrobione
- szacunek zastępuje tylko brak, wartość z tekstu ma pierwszeństwo; pomiar w `ewaluacja.md`
- PR 74 wdrożony: 117 żądań w czasie wdrożenia bez błędu, najdłuższe trwało 9,5 s
- odczyt przepisu ze zdjęcia działa na telefonie autora (zrzut ekranu)

### Otwarte

## 2026-12-31: krok 8.4, model uzupełnia nowe składniki

### Ustalone z autorem
- nowe składniki z przepisów uzupełnia model, bez pracy użytkowników i bez panelu do zatwierdzania (ADR 0012)

### Zrobione
- zadanie w tle: alergeny, grupy, wartości odżywcze i waga sztuki; migracja V23
- pomiar Haiku i Opusa, łącznie około 1,8 USD: żaden nie przeoczył alergenu, więc zostaje tańszy Haiku

### Otwarte
- przy dietach nie ma ostrzeżenia, że grupy oszacował model
- witamin i składników mineralnych model nie podaje

## 2026-12-31: krok 8.3, próba na telefonie

### Zgłoszone przez autora
- Android: zapis odczytanego przepisu kończy się komunikatem „Coś poszło nie tak”, także po ponownej próbie
- po wdrożeniu PR 70 i 72 przepis zapisał się na telefonie

### Zrobione
- tekst ze znakiem zerowym albo uciętym emoji dawał błąd 500; takie znaki są teraz usuwane przed zapisem
- komunikaty podają kod błędu, żeby było wiadomo, co zawiodło
- CI nie zajmuje już portu 443 maszyny GitHuba; nie wiadomo, co go tam blokowało
- na życzenie autora: 93 nowe składniki z alergenami, wartościami i szacowanymi opakowaniami; import dodaje brakujące
- „2 opakowania (2 x 15 g)” to 30 g, a przy różnych liczbach pole zostaje puste
- decyzja autora: sesje w bazie (Spring Session JDBC, migracja V22) i Caddy czekający do minuty na aplikację;
  w próbie żądania wysłane przy zatrzymanej aplikacji zaczekały około 8 s i dostały odpowiedź
- lista 8.3 sprawdzona przez Claude w oknie o rozmiarze telefonu, ale nie na prawdziwym telefonie

### Otwarte
- alergeny nowych składników przypisał Claude; obowiązują po sprawdzeniu przez autora w PR
- „bez śliwek” wyklucza tylko świeże, a nie suszone; tak samo inne owoce, które mają osobną suszoną wersję
- przyczyna błędu zapisu nie jest potwierdzona: najbardziej prawdopodobne są znaki, których baza nie przyjmuje
- na telefonie zostały do sprawdzenia: plan, wymiana, ocena, PDF, preferencje i przepis z aparatu
- sesja wygasa po 30 minutach bez użycia, a zamknięcie aplikacji może ją skończyć wcześniej; dłuższe logowanie do decyzji autora

## 2026-12-31: krok 8.2, lista zakupów w PDF

### Ustalone przez autora
- PDF tworzy serwer, a nie drukowanie z przeglądarki

### Zrobione
- przycisk „Pobierz PDF” pod listą zakupów i `POST /api/plans/shopping-list/pdf`, bez nowej biblioteki
- PR 68 (krok 7.6) scalił się przez pomyłkę mimo nieudanego CI; zawiódł zajęty port na maszynie GitHuba, a nie testy. Wdrożenie
  zostało zatrzymane przed serwerem i ruszyło dopiero po udanym CI na `main`

### Otwarte
- pobieranie PDF na prawdziwym telefonie, zwłaszcza w aplikacji zainstalowanej na iPhonie

### Następny krok
8.3, sprawdzenie planu, PDF-u i dodawania przepisu na prawdziwym telefonie przez autora.

## 2026-12-31: krok 7.6, własne dania w planach

### Ustalone przez autora
- dania dodane przez użytkownika mają premię podobną do polubionych, a użytkownik może wybrać plan tylko z nich

### Zrobione
- premia `own-bonus: 1` z pomiaru (`ewaluacja.md`) i pole „Tylko z moich przepisów” przy sprawdzaniu prośby
- naprawiony błąd z kroku 6.5b: premia obniżała koszt planu poniżej progu odrzucenia, więc polubione danie mogło się powtórzyć,
  gdy przepisów było za mało

### Otwarte
- „tylko z moich przepisów” wpisane w zdaniu nie zaznacza pola; robi to użytkownik
- listy własnych przepisów z poprawianiem i usuwaniem nie ma; do decyzji autora

### Następny krok
Przegląd kryteriów etapu 7, potem etap 8. Najpierw propozycja i zgoda autora.

## 2026-12-31: krok 7.5, składniki spoza katalogu produktów

### Ustalone przez autora
- danie ze składnikiem, którego nie ma w Lidlu ani Biedronce, może być w planie, a składnik jest w części „Kup samodzielnie”
- przy podobnych daniach plan woli te, które da się w całości kupić w wybranym sklepie
- gdy prośba wyklucza alergen lub grupę, danie z nieznanym składnikiem nadal odpada

### Zrobione
- pole `buyElsewhere` w planie i nowa właściwość `elsewhere-cost`; wartość 1 z pomiaru (`ewaluacja.md`)
- danie o nieznanych wartościach odżywczych nie jest już karane w planach z celem kcal

### Otwarte
- składnik dostępny tylko w drugim sklepie nadal odrzuca danie, dopóki wystarcza jeden sklep

### Następny krok
7.6, premia dla własnych dań i plan tylko z nich. Najpierw propozycja i zgoda autora.

## 2026-12-31: krok 7.4, ekran dodawania przepisu

### Zrobione
- widok „Dodaj przepis”: zdjęcie, PDF, link albo tekst, potem formularz do poprawienia i zapis; przepis widzi tylko jego autor
- zdjęcie stoi obok formularza, a przy kilku przepisach na zdjęciu każdy ma własny formularz
- szkic używa nazw składników ze słownika; ponowny pomiar Haiku bez zmian (`ewaluacja.md`)
- zdjęcia w formacie, którego serwer nie czyta, przeglądarka zamienia na JPEG; sprawdzone na WebP w Chromium

### Otwarte
- HEIC na prawdziwym iPhonie nie jest sprawdzony; według zgłoszeń WebKit Safari samo zamienia go na JPEG
- danie ze składnikiem, którego nie ma w katalogu produktów, nadal nie trafia do planów; strona mówi o tym po zapisie (krok 7.5)
- listy własnych przepisów z poprawianiem i usuwaniem nie ma; do decyzji autora

### Następny krok
7.5, składniki spoza katalogu produktów. Najpierw propozycja i zgoda autora.

## 2026-12-31: krok 7.3, przepis ze zdjęcia i PDF

### Zrobione
- `POST /api/recipe-drafts/from-file`: zdjęcie JPEG lub PNG albo PDF, do 10 MB; niczego nie zapisuje
- PDF z tekstem czyta biblioteka PDFBox 3.0.8, a zdjęcia i skany model, który tylko przepisuje z nich tekst
- pomiar na udawanych zdjęciach: Haiku 65 z 65 składników części testowej, `gemma4:e4b` 61 z 65 (`ewaluacja.md`)
- próba na 3 zdjęciach zeszytu od autora: po poprawkach Haiku 40-43 z 44 składników, gemma 31 z 44
- z jednego zdjęcia może powstać kilka szkiców, a niepełny sąsiedni przepis jest pomijany z informacją
- „jajko” i „jaja” mają teraz wspólny rdzeń, więc kod łączy je także przy szukaniu pominiętych składników
- na rozmytym zdjęciu Haiku pomylił łososia z kurczakiem, więc szkic z obrazu zawsze prosi o porównanie ze zdjęciem

### Otwarte
- pomiar na innym piśmie ręcznym; polecenie dla modelu poprawialiśmy na zdjęciach jednego zeszytu
- iPhone zapisuje zdjęcia jako HEIC, a tego formatu aplikacja nie czyta; w kroku 7.4 trzeba sprawdzić, czy przeglądarka
  sama zamieni je na JPEG

### Następny krok
7.4, ekran dodawania przepisu. Najpierw propozycja i zgoda autora.

## 2026-12-31: kalorie osób w preferencjach

### Zrobione
- autor zgłosił, że w preferencjach przy liczbie osób brakuje dziennego zapotrzebowania na kalorie; teraz każda osoba ma pole
- zapisane kalorie trafiają do prośby, w której ich nie podano; kalorie z prośby są ważniejsze
- gdy prośba dotyczy innej liczby osób niż zapisana, zapisanych kalorii nie używamy, bo nie wiadomo, kogo dotyczą

## 2026-12-31: krok 7.2, przepis z linku

### Ustalone przez autora
- przykładową stronę z przepisem wskazał autor
- dania dodane przez użytkownika mają premię jak polubione, a użytkownik może wybrać plan tylko z własnych (krok 7.6)

### Zrobione
- `POST /api/recipe-drafts/from-link`: bezpieczne pobranie strony, dane schema.org albo treść strony; niczego nie zapisuje
- nowa biblioteka jsoup 1.24.1 do czytania HTML
- pomiar na 12 prawdziwych stronach: Haiku 78 z 80 składników części testowej, `gemma4:e4b` 62 z 80 (`ewaluacja.md`)

### Otwarte
- strony z przepisami zwykle zabraniają kopiowania. Przepis z linku ma być widoczny tylko dla osoby, która go dodała
- strony, które pokazują przepis dopiero przez JavaScript, i mikrodane schema.org nie są obsługiwane

### Następny krok
7.3, przepis ze zdjęcia i PDF. Najpierw propozycja i zgoda autora.

## 2026-12-31: krok 7.1, odczyt przepisu z tekstu

### Ustalone przez autora
- etap 7 podzielony na kroki 7.1-7.5 (`plan.md`)
- przepisu ze składnikiem spoza katalogu produktów nie ukrywamy, bo pełna baza obu sklepów jest trudna do zebrania

### Zrobione
- `POST /api/recipe-drafts` zamienia tekst na pola przepisu i pytania o braki; niczego nie zapisuje
- limit odpowiedzi lokalnego modelu podniesiony z 500 do 3000 tokenów, bo przepis się nie mieścił
- pomiar na 20 tekstach: Haiku poprawnie odczytał 65 z 65 składników części testowej, `gemma4:e4b` 61 z 65 (`ewaluacja.md`)

### Otwarte
- strona nie ma jeszcze ekranu dodawania przepisu (krok 7.4)
- teksty powyżej 4000 znaków; wróci w kroku 7.2, bo strony są dłuższe

### Następny krok
7.2, przepis z linku. Najpierw propozycja i zgoda autora.

### Poprawka: warzywa i owoce na sztuki
- autor zgłosił, że lista każe kupić 1000 g cebuli, z czego 850 g zostaje
- osiem produktów jest teraz na sztuki, a lista pokazuje np. „2 szt. (ok. 200 g)”; resztki tych produktów spadły średnio
  z 2421 g do 175 g na plan (`ewaluacja.md`)
- wagi sztuk są szacunkowe; do sprawdzenia przez autora

## 2026-12-31: krok 6.6, redesign strony

### Zrobione
- zamiast rozmowy trzy kroki: prośba, sprawdzenie, plan; każdy ma adres, więc działa przycisk „Wstecz”
- lista zakupów obok planu na komputerze, a na telefonie pod planem, z przyciskiem na górze
- najważniejsze pola od razu, a dieta, wykluczenia, czas i kalorie w zwijanych częściach z podsumowaniem
- wylogowanie i usuwanie konta są w „Preferencjach”; `chat.*` nazywa się teraz `app.*`
- sprawdzone w przeglądarce: szerokość 320, 375 i 1280 pikseli, jasny i ciemny motyw, błędy, klawiatura

### Otwarte
- strona nie pokazuje opisu planu z modelu (`POST /api/plan-descriptions`), tak jak przed zmianą; do decyzji autora
- wygląd na prawdziwym telefonie sprawdza autor, po wdrożeniu

### Następny krok
Etap 7, po scaleniu zmian z etapu 6.

## 2026-12-31: krok 6.5b, oceny wpływają na plan

### Ustalone przez autora
- etap 6 do końca, a przed etapem 7 redesign strony: intuicyjna, nowoczesna, zgodna z dobrymi praktykami UI/UX

### Zrobione
- danie z plusem ma premię w algorytmie, a z minusem trafia do planu tylko z konieczności
- pomiar pięciu wielkości premii; wybrana 1: lubianych dań jest ponad dwa razy więcej, a nielubianych prawie nie ma

## 2026-12-31: krok 6.5a, oceny dań

### Zrobione
- przyciski „Lubię” i „Nie lubię” przy każdym daniu w planie; ponowne kliknięcie usuwa ocenę
- lista ocenionych dań w „Preferencjach”, bo danie z minusem może się już nie pojawić w planie
- oceny widzi tylko ich właściciel, a znikają razem z kontem

### Otwarte
- oceny jeszcze nie wpływają na plan; to krok 6.5b, z pomiarem i decyzją autora

## 2026-12-31: krok 8.1, instalacja na telefonie

### Zrobione
- manifest i ikony, więc przeglądarka może zainstalować stronę jako aplikację z własną ikoną i bez paska adresu
- bez service workera: aplikacja i tak wymaga internetu, a Chrome nie potrzebuje go do instalacji

### Otwarte
- instalację i logowanie w zainstalowanej aplikacji trzeba sprawdzić na telefonie, po wdrożeniu

## 2026-12-31: krok 10.1d, e-mail o nowym koncie

### Zrobione
- przy pierwszym logowaniu nowej osoby administrator dostaje e-mail przez API Resend, bez nowej zależności
- awaria poczty nie blokuje logowania; konto i tak widać na liście „Konta”
- polityka prywatności wymienia to powiadomienie

### Otwarte
- przed wdrożeniem autor tworzy w Resend osobny klucz tylko do wysyłki i zapisuje go w GitHubie jako sekret
  `MEALPLANNER_RESEND_API_KEY`; bez niego wdrożenie się zatrzyma
- prawdziwej wysyłki jeszcze nie sprawdzono

### Następny krok
Kopie bazy poza serwerem.

## 2026-12-31: krok 10.1c, Haiku na serwerze

### Ustalone przez autora
- próba Claude Haiku 5.5 zamiast modelu lokalnego na serwerze
- administrator ma dostać e-mail, gdy ktoś się zarejestruje i czeka na zatwierdzenie

### Zrobione
- interfejs `LanguageModel` z wersją dla Ollamy i Anthropic, wybieraną w konfiguracji; polecenia bez zmian
- pomiar: 40/40 i 19/20 próśb, 1 z 26 planów bez opisu, około 0,0008 USD za prośbę z opisem (`ewaluacja.md`)
- polityka prywatności i strona mówią, że prośby czyta zewnętrzny model
- workflow sprawdza klucz do modelu i kończy się błędem, gdy nie działa
- aplikacja opublikowana w Google; pełne logowanie na serwerze działa, potwierdził autor

### Otwarte
- przed wdrożeniem autor dodaje sekret `MEALPLANNER_ANTHROPIC_API_KEY` i limit wydatków w Anthropic
- na serwerze został nieużywany plik `gemma4:e4b`
- Google pokaże nazwę „Meal Planner” na ekranie zgody dopiero po weryfikacji marki

### Następny krok
Wdrożenie z Haiku, potem kopie zapasowe. PWA na życzenie autora można zrobić wcześniej niż w etapie 8.

## 2026-12-31: krok 10.1b, polityka prywatności i pierwsze wdrożenie

### Ustalone przez autora
- w polityce prywatności jest imię, nazwisko i adres Gmail autora
- po niej aplikacja ma być opublikowana w Google, żeby każdy mógł się zalogować, a nie tylko osoby z listy testowej

### Zrobione
- pierwsze wdrożenie: strona, HTTPS i przekierowanie do Auth0 działają, a porty bazy, aplikacji i Ollamy są zamknięte
- Auth0 wysyła pocztę przez Resend i używa własnych kluczy Google
- `privacy.html`, publiczna i podlinkowana ze strony startowej

### Otwarte
- `gemma4:e4b` nie mieści się w 7,6 GB pamięci serwera (`signal: killed`), więc odczyt prośby tam nie działa; ostatni krok
  workflow mimo to pokazał sukces
- następny jest pomiar Haiku 5.5; jeśli wejdzie do użytku, politykę trzeba najpierw zmienić, bo mówi, że prośby nie
  trafiają do zewnętrznego dostawcy modelu
- pełnego logowania na serwerze nikt jeszcze nie potwierdził

### Następny krok
Publikacja w Google, potem pomiar Haiku.

## 2026-12-31: krok 10.1, wdrożenie na VPS

### Ustalone przez autora
- wdrożenie przed ocenami dań (6.5), choć etapy 7-9 nie są zrobione

### Zrobione
- `Dockerfile`, `deploy/compose.yml` (Caddy, aplikacja, baza, Ollama), `deploy/deploy.sh` i workflow Deploy
- CI uruchamia ten sam układ bez modeli i sprawdza HTTPS oraz adres powrotu do Auth0
- rekord DNS w Cloudflare wskazuje na serwer

### Otwarte
- workflow można uruchomić dopiero po scaleniu; dostępu SSH i pamięci serwera nikt jeszcze nie sprawdził
- szybkość `gemma4:e4b` na procesorze pokaże pierwsze wdrożenie
- przed zaproszeniem innych osób: kopie zapasowe, własne klucze Google i SMTP w Auth0

### Następny krok
Pierwsze wdrożenie i pomiar, potem kopie zapasowe.

## 2026-12-31: krok 6.4b, usuwanie konta

### Ustalone przez autora
- adres docelowy: `meal-planner.mpospieszynski.pl`, własny VPS

### Zrobione
- `DELETE /api/account` i „Usuń konto” na stronie: konto, preferencje i własne przepisy znikają z bazy; działa też dla
  kont czekających i odrzuconych
- po usunięciu strona wylogowuje, a trwająca gdzie indziej sesja nie ma dostępu do niczego
- Auth0 przyjmuje adresy produkcyjne; zmienne i sekrety wdrożenia są w środowisku `production` w GitHubie

### Otwarte
- nazwy składników z usuniętych przepisów zostają we wspólnym słowniku, bez informacji o autorze
- osoba odrzucona może usunąć konto i zgłosić się jeszcze raz, ale znowu czeka na zatwierdzenie
- kopie zapasowe (etap 10) będą zawierać usunięte dane, dopóki nie wygasną; trzeba ustalić, jak długo je trzymamy
- wylogowania z Auth0 zaraz po usunięciu konta nie sprawdzono
- wdrożenia jeszcze nie ma: brakuje rekordu DNS, obrazu aplikacji, serwera HTTPS i workflow; za serwerem HTTPS aplikacja
  musi znać swój zewnętrzny adres, inaczej wyśle do Auth0 zły adres powrotu

### Następny krok
6.5: oceny dań z pomiarem, po zgodzie autora.

## 2026-12-31: krok 6.4a, preferencje i zgoda

### Zrobione
- preferencje przy koncie (V19, `/api/preferences`, przycisk „Preferencje” na stronie): osoby, dieta, wykluczenia, alergeny
- alergeny tylko po osobnej zgodzie, której pilnuje też baza; wycofanie zgody je usuwa
- kod dodaje preferencje do odczytanej prośby: wykluczenia się sumują, zostaje ostrzejsza dieta, a liczba osób z prośby
  jest ważniejsza od zapisanej; użytkownik widzi całość w formularzu i może ją zmienić
- odczyt 40 próśb bez zmian: 38/40 w pełni poprawnych
- Auth0: adresy powrotu i wylogowania zapisane w zakładce URLs, strona logowania już się pokazuje

### Otwarte
- pełne logowanie przez Auth0 (wpisanie hasła i powrót do aplikacji) sprawdza autor
- informacja o przekazywaniu treści dostawcy modelu, potrzebna przed włączeniem płatnego modelu dla użytkowników

### Następny krok
6.4b: usuwanie konta z danymi.

## 2026-12-31: krok 6.3, składniki zmienia administrator

### Zrobione
- alergeny, grupy i odmiany składnika oraz rozpoznawanie składników tylko dla administratora; listę czytają wszyscy zatwierdzeni
- `docs/logowanie.md`: dwa błędy z pierwszej konfiguracji Auth0 i ich przyczyny

### Otwarte
- Auth0 odrzuca adres powrotu, autor poprawia ustawienie aplikacji w Auth0

### Następny krok
6.4: zgoda na dane o alergiach, zapisane preferencje, usuwanie konta z danymi.

## 2026-12-31: krok 6.2, własne przepisy

### Zrobione
- przepis dodany przez API ma właściciela i widzi go tylko on (V18); przepisy z importu i dodane wcześniej są wspólne
- jeden warunek SQL dla wyszukiwania, planu, wymiany, opisu i odczytu po ID; testy z dwiema osobami
- ewaluacja trzech sposobów wyszukiwania: ta sama jakość; wariantów z rerankerem nie powtarzano

### Otwarte
- słownik składników jest wspólny: nazwę nowego składnika z prywatnego przepisu widzą inni zatwierdzeni użytkownicy
- na stronie nie ma jeszcze dodawania przepisu, działa tylko przez API (etapy 7 i 8)

### Następny krok
6.3: zmiana alergenów i odmian składnika tylko dla administratora.

## 2026-12-31: krok 6.1b, ekran administratora

### Zrobione
- lista kont, zatwierdzenie, odrzucenie i odebranie dostępu (`/api/admin/accounts` i przycisk „Konta” na stronie)
- administrator to konto z potwierdzonym adresem z `MEALPLANNER_ADMIN_EMAIL`; nie zmieni własnego dostępu

### Otwarte
- logowanie przez prawdziwe Auth0 sprawdza autor po założeniu konta

### Następny krok
6.2: własne przepisy widoczne tylko dla właściciela.

## 2026-12-31: krok 6.1a, logowanie

### Ustalone przez autora
- Auth0: konto Google albo e-mail z hasłem
- nowe konto działa dopiero po zatwierdzeniu przez administratora

### Zrobione
- ADR 0009, logowanie, konta ze statusem (V17), blokada całego API bez zatwierdzonego konta, ochrona CSRF, wylogowanie
- profil `local-login` do prób i pomiarów, instrukcja w `docs/logowanie.md`
- cała droga sprawdzona w przeglądarce z atrapą dostawcy

### Otwarte
- logowanie przez prawdziwe Auth0 sprawdza autor po założeniu konta
- do kroku 6.1b wejdzie tylko administrator

### Następny krok
6.1b: ekran administratora.

## 2026-12-31: krok 5b.4, witaminy i składniki mineralne

### Ustalone przez autora
- osiem wartości, tylko informacyjnie; przy brakach w danych suma „co najmniej” z nazwą składnika
- życzenie: zalogowana osoba ocenia danie na plus lub minus, a plan częściej proponuje lubiane (etap 6, szczegóły to propozycja)

### Zrobione
- wartości z tych samych pozycji USDA, migracja V16, `micronutrients` przy dniu planu i lista na stronie; ponowny import jest potrzebny
- normy sprawdzone w załączniku XIII rozporządzenia 1169/2011 w wersji z legislation.gov.uk (tekst brytyjski; EUR-Lex nie odpowiedział)
- plany bez zmian: te same wyniki pomiaru z celami 1700 i 2500 kcal co w kroku 5e

### Następny krok
Etap 6 (konta), zaczynając od wyboru dostawcy tożsamości (ADR). Wdrożenie: autor konfiguruje VPS i środowisko `production` na GitHubie.

## 2026-12-31: krok 5e, przekąska

### Ustalone przez autora
- przekąska to czwarty posiłek, tylko na życzenie; domyślnie zostają trzy
- udziały z przekąską: śniadanie 25%, obiad 35%, przekąska 10%, kolacja 30%

### Zrobione
- `SNACK` w bazie (V15), API, planowaniu, opisie i na stronie; przekąskę i liczbę posiłków ze zdania odczytuje kod
- 10 nowych przepisów i 3 istniejące oznaczone też jako przekąska; ponowny import jest potrzebny
- ewaluacja wyszukiwania (6 wariantów), planów i odczytu próśb powtórzona; ADR 0007 bez zmian

### Otwarte
- oceny nowych przepisów w `evaluation/search/queries.json` zatwierdza autor w pull requeście
- cel 2500 kcal nadal bywa nieosiągany, także z przekąską (`docs/ewaluacja.md`)

### Następny krok
5b.4 (witaminy i minerały, tylko informacyjnie) albo etap 6 (konta), do wyboru przez autora. Wdrożenie: autor konfiguruje
VPS i środowisko `production` na GitHubie.

## 2026-12-31: krok 5d, cele osób

### Ustalone przez autora
- każda osoba ma swój cel kalorii; dania są wspólne, porcje osobne
- liczby kcal ze zdania odczytuje kod, a nie model
- największa porcja to 2,0 zwykłej

### Zrobione
- `targets` zamiast `target`, `portions` zamiast `portion`, wartości odżywcze każdej osoby
- pola kalorii dla każdej osoby na stronie; niejasne liczby w zdaniu dają pytanie

### Otwarte
- w planie na 7 dni cel 2500 kcal nadal bywa nieosiągany (`docs/ewaluacja.md`)

### Następny krok
5e: przekąska jako czwarty posiłek na życzenie, potem 5b.4 albo etap 6. Wdrożenie: autor konfiguruje VPS i środowisko `production` na GitHubie.

## 2026-12-31: krok 5c, strona czatu

### Ustalone przez autora
- strona czatu do testów lokalnych przed 5b.4 i kontami

### Zrobione
- strona pod `/`, sprawdzona w przeglądarce na komputerze i w rozmiarze telefonu
- autor przygotowuje VPS: osobne konta `vpsadmin` i `deploy`, logowanie kluczem

### Zaproponowane, jeszcze niezaakceptowane
- wdrożenie: GitHub Actions uruchamiane ręcznie, obraz w rejestrze GitHuba; publicznie dopiero po etapie 6

### Następny krok
Uwagi autora po próbach, potem 5b.4 albo etap 6.

## 2026-12-31: krok 5b.3, cel dzienny

### Ustalone przez autora
- porcja dopasowuje się do celu osoby; cel jest opcjonalny

### Zrobione
- `target` w prośbie o plan, `portion` przy posiłku, waga celu 5 wybrana na `dev`
- z celem 2000 kcal średnie odchylenie energii spada z 27,6% do 8,8%, a resztki rosną o 1,45 opakowania

### Zaproponowane, jeszcze niezaakceptowane
- prosta strona czatu jako następny krok, przed 5b.4 i kontami, do testów na lokalnych danych
- odczyt celu ze zdania („około 2000 kcal”); dziś model go nie odczytuje
- wdrożenie: GitHub Actions uruchamiane ręcznie, obraz w rejestrze GitHuba, na serwerze osobny użytkownik;
  przed logowaniem (etap 6) aplikacja nie może być publicznie dostępna

### Następny krok
Wybór autora: strona czatu albo 5b.4 (witaminy i składniki mineralne).

## 2026-12-31: krok 5b.2, wartości przepisu i dnia planu

### Zrobione
- tabela `ingredient_nutrition` i import `data/nutrition.json`
- `GET /api/recipes/{id}/nutrition` oraz `nutrition` w planie i po wymianie posiłku
- pomiar wyjściowy: mediana dnia to 1441 kcal i 75 g białka na osobę

### Do decyzji przed 5b.3
- trzy porcje dziennie rzadko dają 2000 kcal, więc trzeba wybrać: porcja dopasowana do celu osoby
  albo sam dobór dań przy stałej porcji

### Następny krok
5b.3: dzienny cel jako koszt w algorytmie.

## 2026-12-31: krok 5b.1, dane o wartościach odżywczych

### Ustalone przez autora
- następny etap to wartości odżywcze, przed kontami
- dane z USDA FoodData Central

### Zrobione
- `data/nutrition.json`: energia, białko, tłuszcz, węglowodany bez błonnika i błonnik dla 85 składników
- wagi sztuk dla jajka, cytryny, papryki, banana i awokado
- aplikacja jeszcze tych danych nie używa

### Otwarte
- dzienny cel (5b.3): oficjalnych wartości nie udało się jeszcze odczytać ze źródła
- VPS: 8 GB z modelem przez API albo 16 GB z modelem lokalnym; to szacunek, do pomiaru przed wdrożeniem

### Następny krok
5b.2: wartości przepisu i dnia planu na osobę.

## 2026-12-31: krok 5.7, wymiana posiłku

### Ustalone przez autora
- wymiana jednego posiłku zostawia resztę planu, a wykluczenia nadal obowiązują
- plan podaje listę produktów wspólnych dla kilku dań, wyliczoną przez kod
- docelowo na życzenie PDF z listą zakupów do wydruku; dopisany do etapu 8

### Zrobione
- `POST /api/plans/swaps` i `sharedProducts` w planie
- kryteria etapu 5 sprawdzone na 44 planach: 0 naruszeń, 0 podziałów na dwa sklepy, resztki 37,6% (`dev`) i 35,3% (`test`)

### Zaproponowane, jeszcze niezaakceptowane
- etap o wartościach odżywczych jako następny, przed kontami (`docs/zalozenia.md`, decyzja 14)
- „orzechy” nie obejmują orzeszków ziemnych; bez podanej ochoty na dania szukamy „domowe jedzenie”

### Następny krok
Wybór autora: wartości odżywcze albo etap 6 (konta).
Nadal otwarte: ceny produktów.

## 2026-12-31: krok 5.6, opis planu

### Ustalone przez autora
- opis powstaje osobnym żądaniem, kod go sprawdza, a po dwóch błędach plan zostaje bez opisu

### Zrobione
- `POST /api/plan-descriptions`; opis dostały 22 i 24 z 26 planów w dwóch przebiegach, liczby w `docs/ewaluacja.md`
- kontrola zaostrzona po przeczytaniu opisów, bo pierwsza wersja przepuszczała nieprawdę
- język opisów jest słaby: wyliczanki z błędami odmiany

### Pytanie autora
Czy plany będą zdrowe i zbilansowane pod kątem makro- i mikroskładników? Dziś nie. Propozycja: `docs/zalozenia.md`, decyzja 14.

## 2026-12-31: krok 5.5, odczyt prośby

### Ustalone przez autora
- gemma4:e4b za interfejsem odczytuje prośbę
- model tylko przepisuje wykluczenia, a zamienia je kod; nieznane słowo albo brak dni lub osób oznacza pytanie

### Zrobione
- `POST /api/plan-requests`; na 20 nowych prośbach w całości poprawnie 17, żaden alergen nie zginął
- dodatkowe zabezpieczenie: kod sam szuka alergenów w zdaniu i pyta o te, które model pominął

## 2026-12-31: krok 5.5a, pomiar lokalnych modeli

### Zrobione
- 40 próśb i skrypt `evaluation/requests/run.py`; w całości poprawnie: gemma4:e4b 34/40, qwen3.5:4b 31/40
- oba modele gubią część wykluczeń, także alergeny; szczegóły w `docs/ewaluacja.md`

## 2026-12-31: krok 5.4, lista zakupów, resztki i spiżarnia

### Ustalone przez autora
- zapasy z domu podaje się w prośbie o plan, a spiżarni nie zapisujemy w bazie, dopóki nie ma kont
- plan z jednego sklepu ma pierwszeństwo także wtedy, gdy ma ostrzeżenie o alergenie, a plan z dwóch by go nie miał

### Zrobione
- `pantry` w prośbie; w odpowiedzi `shoppingList`, `leftovers` i `pantry` zamiast `purchases`
- odsetek resztek zmierzony pierwszy raz: 37,6% na `dev` (3 dni, 2 osoby, bez zapasów)
- próba: resztki i spiżarnia z jednego planu podane w następnej prośbie skróciły listę zakupów z 15 do 4 pozycji
- mały zapas nie zawsze jest zużywany: 100 g fety nie zmieniło planu, bo lepiej pasowały inne przepisy

## 2026-12-31: krok 5.3, dwa sklepy tylko z konieczności

### Ustalone przez autora
- najpierw plan z jednego sklepu; dwa dopiero, gdy żaden nie wystarcza, a w drugim tylko to, czego nie ma w głównym

### Zrobione
- `POST /api/plans` dzieli zakupy z konieczności i podaje `secondStore`; każdy produkt ma swój sklep
- test 60 losowo przerzedzonych katalogów: algorytm nie przeoczył żadnego planu z jednego sklepu (1 dzień, 3 posiłki)
- na obecnych danych podział się nie zdarza, bo oba sklepy mają wszystkie składniki poza wodą

## 2026-12-31: krok 2.4b, pomiar agenta składników przez API

### Ustalone przez autora
- waga `position-cost` 0,2 (krok 5.2c)
- klucz `MEALPLANNER_ANTHROPIC_API_KEY` jest w zmiennej środowiskowej; zgoda na pomiar do 3 USD

### Zrobione
- profil `evaluate-recognizer` z limitem kosztu; agent zapisuje zużycie tokenów w metrykach Micrometer
- Opus 5.6: 0 błędnych połączeń na 139 nazw, 68 z 70 odmian, 0,59 USD; próg spełniony

### Zaproponowane, jeszcze niezaakceptowane
- agent zostaje domyślnie wyłączony, bo bez klucza aplikacja by nie wystartowała;
  autor włącza go u siebie zmienną `MEALPLANNER_INGREDIENTRECOGNIZER_ENABLED=true`

## 2026-12-31: krok 5.2c, dopasowanie do zapytania

### Ustalone przez autora
- miejsce przepisu w wynikach wyszukiwania jest składnikiem kosztu planu

### Zrobione
- właściwość `mealplanner.planning.position-cost`; pomiar siedmiu wag: `evaluation/planning/run.py`, wyniki w `docs/ewaluacja.md`
- wybrana waga 0,2, obowiązuje po scaleniu PR przez autora: dopasowanie na `dev` 0,348 -> 0,592, resztki 4,70 -> 7,18 opakowania
- "kurczak", 5 obiadów do 30 minut: plan ma teraz oba pasujące dania (wcześniej żadnego)
- zapytania nieprecyzyjne się nie poprawiły

## 2026-12-31: krok 5.2b, endpoint planu

### Zrobione
- `POST /api/plans`: do 7 dni i 20 osób, domyślnie trzy posiłki, te same filtry co w wyszukiwaniu
- przepis z ostrzeżeniem o alergenie wchodzi do planu tylko z konieczności; decyduje o tym algorytm
- próba na prawdziwych danych i `bge-m3`: plan na 3 dni w 0,5-1,6 s, na 7 dni w 1,2 s
- za mało przepisów na 3 dni bez glutenu i mleka (1 śniadanie) oraz na 7 dni wegańskich (5 śniadań): odpowiedź 422
- słabość: na zapytanie "kurczak" (5 obiadów do 30 minut) plan nie miał żadnego dania z kurczakiem,
  bo algorytm patrzy tylko na resztki, a nie na dopasowanie do zapytania

## 2026-12-31: krok 5.2a, układanie planu

### Ustalone przez autora
- ADR 0008: przeszukiwanie lokalne, resztki w opakowaniach do czasu poznania cen
- reguła różnorodności: składnik najwyżej w jednym posiłku dziennie i w dwóch na każde rozpoczęte 3 dni, także jajka;
  bez limitu są produkty trwałe i podstawowe

### Zrobione
- moduł `planning` (`MealPlanner`), jeszcze bez endpointu, i oznaczenie `staple` dla 8 składników
- dla jednego dnia wynik algorytmu jest równy optimum w obu sklepach (test sprawdza wszystkie kombinacje)
- wszystkie 60 przepisów, 2 osoby, 3 posiłki: resztki w Lidlu 4,78 na 3 dni i 5,68 na 7 dni, w Biedronce 4,49 i 5,36
- 10 000 startów zamiast 1000: na 3 dni bez różnicy, na 7 dni w Biedronce 5,36 zamiast 6,14; trwa 0,2-0,5 s

## 2026-12-31: krok 5.1, algorytm planu

### Ustalone przez autora
- reranker domyślnie wyłączony (ADR 0007)

### Zrobione
- próba czterech sposobów układania planu na naszych danych: `evaluation/planning-sample/run.py`
- ADR 0008: przeszukiwanie lokalne z wieloma startami; obowiązuje po scaleniu PR przez autora
- plan z najmniejszymi resztkami jest monotonny (5 puszek pomidorów w 3 dni)

## 2026-12-31: krok 4.4, drugi reranker i wybór

### Ustalone przez autora
- drugi reranker to `polish-reranker-roberta-v3`

### Zrobione
- drugi reranker działa w kontenerze TEI, tylko na życzenie: `docker compose --profile rerank up -d`
- nDCG@10 na `dev`: bez rerankera 0,785, `d1:3b` 0,833, polski 0,828; żadna poprawa nie jest wykazana
- na procesorze 20 ocen trwa około 34 s (`d1:3b`) i 2,4 s (polski)
- ADR 0007: reranker domyślnie wyłączony; obowiązuje po scaleniu PR przez autora
- kryteria etapu 4 są spełnione: tabela wypełniona, wybór wynika z danych

## 2026-12-31: krok 4.3, pierwszy reranker

### Ustalone przez autora
- pierwszy reranker to `d1:3b`, lokalnie przez Ollamę

### Zrobione
- `RecipeReranker` i profil `rerank`; wariant D: nDCG@10 na `dev` 0,832 wobec 0,785, na `test` 0,856 wobec 0,827
- poprawa na `dev` nie jest wykazana (przedział od -0,010 do 0,110), a p95 rośnie z 28 do 1362 ms,
  więc reranker jest domyślnie wyłączony do decyzji w 4.4
- licencja `d1` (LFM 1.0) nie pozwala na użycie komercyjne firmom z przychodem od 10 mln USD rocznie

## 2026-12-31: krok 4.2, RRF

### Zrobione
- tryb `hybrid` łączy oba wyszukiwania metodą RRF; przepisy z ostrzeżeniem zostają za pewnymi
- wariant C: nDCG@10 na `test` 0,827 wobec 0,798 dla wektorów, ale na `dev` tyle samo (0,785)
- domyślne zostaje wyszukiwanie wektorowe, bo wariant wybieramy na `dev`

## 2026-12-31: krok 4.1b, diety i grupy składników

### Ustalone przez autora
- 4.1b przed 4.2

### Zrobione
- grupy składników i diety (wegetariańska, wegańska) jako filtr SQL; nDCG@10 na `test` wzrosło z 0,772 do 0,798
- `foodGroups` 85 składników w `data/ingredients.json` przypisał Claude; obowiązują po sprawdzeniu przez autora w PR

## 2026-12-31: krok 4.1, filtry SQL

### Ustalone przez autora
- kolejność etapu 4: filtry, RRF, pierwszy reranker, drugi reranker
- alergeny zależne od producenta: najpierw przepisy pewne, a gdy jest ich za mało, także niepewne z ostrzeżeniem

### Zrobione
- filtr alergenów, składników, czasu i posiłku w obu wyszukiwaniach; nDCG@10 na `test` wzrosło z 0,622 do 0,772
- `possibleAllergens` 16 składników w `data/ingredients.json`, przepisane z notatek; obowiązują po sprawdzeniu przez autora w PR
- "za mało" oznacza dziś mniej przepisów niż limit wyników (10 w API); w etapie 5 zdecyduje o tym algorytm planu

## 2026-12-31: krok 3.4, wyszukiwanie pełnotekstowe

### Ustalone przez autora
- PostgreSQL 19 zamiast 18, bo ma wbudowaną polską odmianę (ADR 0006)

### Zrobione
- wariant A zmierzony: na części `test` nDCG@10 0,595 wobec 0,622 dla wektorów; domyślne zostaje wyszukiwanie wektorowe
- wersja 19 ma osobny wolumen `db-data-19`; stary `db-data` został, był w nim klaster bez tabel aplikacji
- Flyway ostrzega przy starcie, że nie był jeszcze sprawdzany z PostgreSQL 19; migracje i testy przechodzą
- pierwsze zielone CI: `main` po kroku 3.3, około 24 minut razem z czekaniem na maszynę

Etap 3 jest ukończony.

## 2026-12-30: przegląd dokumentacji, nowe wymagania

### Ustalone przez autora
- plan korzysta z produktów z Lidla i Biedronki i dąży do zużycia całych zakupów
- zakupy w miarę możliwości w jednym sklepie; podział na dwa tylko z konieczności,
  gdy z produktów żadnego pojedynczego sklepu nie da się ułożyć planu; sama oszczędność to za mało
- plan domyślnie obejmuje cały dzień (śniadanie, obiad, kolacja), chyba że użytkownik
  poprosi o inny zakres
- przepisy do planu wybiera algorytm, model tylko opisuje plan (ADR 0002, zasada 2 w CLAUDE.md)
- prosta aplikacja dodaje przepis ze zdjęcia, obrazka lub PDF i dopytuje o braki; w przyszłości także z wklejonego linku do strony
- zdalny dostęp, wdrożenie na VPS (ADR 0003)
- logowanie, każdy użytkownik ma własne preferencje i przepisy
- aplikacja mobilna jako PWA, do korzystania z planera i dodawania przepisów
- kod pisze Claude, małymi krokami; każdy krok to osobny pull request, który autor przegląda i scala
- prywatne repozytorium na GitHubie: `michalpospieszynski/meal-planner-rag`
- architektura zaakceptowana, etap 0 zamknięty (commit autora „Complete stage 0”)
- przepis może pasować do kilku posiłków, lista jest zapisana w bazie, nie wynika z rerankingu
- embeddingi: `bge-m3` przez Ollamę, własny SQL zamiast `PgVectorStore` (ADR 0004)
- modele najpierw za darmo, przez Ollamę; płatne API tylko, gdy pomiar pokaże, że trzeba
- nieznany składnik zapisujemy z alergenami "nieznane", przepisu nie odrzucamy
- odmiany nazw składników: decyzje trzyma słownik; agent z modelem Opus 5.6 sam łączy składniki, gdy wynik
  nie budzi wątpliwości, a wątpliwe zatwierdza człowiek
- ten sam składnik to taki, który w sklepie kupuje się jako to samo: natka pietruszki, łosoś wędzony, cukier puder,
  masło klarowane i pomidorki koktajlowe są osobne; sok z cytryny, śmietana 18% i czerwona cebula nie
- rozpoznawaniem składników zajmie się osobny agent z dużym modelem online, bo małe modele robiły błędy;
  do pozostałych zadań najpierw tańsze opcje
- import z pliku JSON w repozytorium; próbkę 10 przepisów napisał Claude, nikt ich jeszcze nie ugotował
- kolejne przepisy też pisze Claude (razem 60), nikt ich jeszcze nie ugotował
- katalog produktów: prawdziwe gramatury z Open Food Facts, braki oszacowane, na razie bez cen;
  `data/products.json` jest na licencji ODbL (`data/README.md`)
- waga sztuki to kolumna składnika, nie osobna tabela; wartości w `data/ingredients.json` są szacunkowe
- etap 3 zaczęty mimo dwóch otwartych punktów: pomiaru agenta składników (2.4b, czeka na klucz API)
  i pierwszego zielonego CI (etap 1); żaden nie blokuje etapu 3
- zbiór testowy z kroku 3.1 i jego oceny zatwierdzone przez autora
- CI: działa tylko najnowsze uruchomienie, starsze są anulowane
- przyjęte wersje: Java 25, Spring Boot 4.2 (użyta 4.2.1), Maven; pakiet `pl.mpospieszynski.mealplanner`

### Zaproponowane, jeszcze niezaakceptowane
- na serwerze mały model językowy, opis planu w tle lub z szablonu. Kandydaci na komputerze autora:
  Qwen3-VL 8B lub Gemma 4 E4B (plan i odczyt zdjęć). Jakość po polsku niesprawdzona.
  Komputer autora: RTX 3060 12 GB, 32 GB RAM, Ollama nie znaleziona
- przepisy po polsku; zastępuje propozycję angielskiego z 2026-12-27
- cel algorytmu: minimum resztek w złotówkach, produkty trwałe przechodzą do spiżarni
- gdy opis modelu nie przejdzie sprawdzenia, system zwraca sam plan bez opisu
- ręczny katalog 100-200 produktów, bo nie znaleźliśmy publicznego API sklepów
- przepis z pliku trafia do bazy dopiero po zatwierdzeniu, ekran w tej samej aplikacji
- ten sam model embeddingów lokalnie i na serwerze, bo wektory z różnych modeli nie są porównywalne
- logowanie przez OIDC, przepisy wspólne i prywatne, limit zapytań na użytkownika
- nowe etapy: 6 konta, 7 odczyt plików, 8 telefon, 9 jakość produkcyjna, 10 VPS, 11 portfolio;
  katalog produktów w etapie 2, optymalizacja w etapie 5
- etap 5 podzielony na kroki 5.1-5.7: najpierw algorytm bez modelu, model na końcu

### Pierwsza próba wyszukiwania (14 polskich przepisów, `bge-m3`; obserwacje, nie ewaluacja)
- trafne na pierwszym miejscu: ryba, zupa na zimę, słodkie śniadanie, makaron, kuchnia azjatycka
- słabe: "danie wegańskie z roślin strączkowych" dało kurczaka na pierwszym miejscu, "coś lekkiego
  na szybko" naleśniki (40 min) przed kanapkami (5 min)
- "danie bez orzechów" zwróciło kurczaka z orzeszkami na trzecim miejscu, więc alergeny muszą
  być filtrem w SQL
- "wymiana opon" ma podobieństwo do 0,42, a "ryba" 0,45, więc stały próg nie odróżni braku wyników
- te zapytania warto dodać do zbioru testowego w etapie 3

### Czy embeddingi rozpoznają odmiany nazw (24 pary, `bge-m3`; mała próba, nie ewaluacja)
- "masło" i "masło orzechowe" mają podobieństwo 0,77, a "jajko" i "jajka" tylko 0,74
- próg bez błędnych połączeń wyłapał 5 z 12 odmian, więc same embeddingi się do tego nie nadają

### Otwarte pytania
- liczba osób. Propozycja: podaje użytkownik, a gdy nie poda, system dopytuje
- wybór modelu językowego i źródło przepisów
- technologia PWA (przed etapem 7)
- dostawca tożsamości (etap 6), dostawca i rozmiar VPS (etap 10)

### Następny krok
Kod etapu 1 scalony (baza na porcie 5433, JDBC zamiast JPA, testy na Testcontainers). CI jeszcze ani razu
się nie wykonało: GitHub nie przydzielał maszyn, nawet próbnemu zadaniu. Autor zdecydował scalić 1.6 bez CI.
Trzeba sprawdzić pierwsze zielone uruchomienie, bez niego etap 1 nie jest zamknięty. Krok 2.1
(składniki i alergeny) i kroki 2.2 (alergeny przez REST) i 2.3 (słownik odmian nazw) scalone, też bez CI. Pomiar 2.4a scalony, też bez CI:
`gemma4:e4b` rozpoznał 35 z 37 odmian, ale zrobił 2 błędne połączenia przy progu 1. Autor uznał to
za nieakceptowalne. Wstępna próba Sonneta 5.6 w Claude Code: 67 z 70 odmian, 0 błędnych połączeń. Autor odłożył pomiar przez API (2.4b), bo nie ma
jeszcze klucza. Agent składników (2.4c, ADR 0005) jest gotowy na udawanym modelu i domyślnie wyłączony; prawdziwego API
jeszcze nie wywołał. Wstępna próba Opusa 5.6 w Claude Code: 68 z 70 odmian, 0 błędnych połączeń. Następne: 2.4b, gdy będzie klucz `MEALPLANNER_ANTHROPIC_API_KEY`, i włączenie agenta. Krok 2.5 (import z `data/recipes.json`) gotowy. Krok 2.6: ponowne indeksowanie działa,
a składniki w embeddingu pogorszyły wyszukiwanie w małej próbie, więc ich nie dodaliśmy (`docs/ewaluacja.md`). Naprawiony błąd:
wyszukiwanie nie zwracało połączeń z bazą i blokowało aplikację po 10 zapytaniach. Potem więcej przepisów. Krok 2.7: alergeny 51 składników są w `data/ingredients.json`;
zaproponował je Claude, obowiązują po sprawdzeniu przez autora w PR. Do rozstrzygnięcia przed filtrem alergenów: co ze składnikami,
których skład zależy od producenta (pole `note`). Ollama 0.40.26 i model `bge-m3` są na komputerze autora. `JAVA_HOME` autora wskazuje na JDK 17, a projekt wymaga JDK 25 (jest w `~/.jdks`).

## 2026-12-27: założenia i plan (sesja w aplikacji Claude)

### Zrobione
- powstała dokumentacja: założenia, architektura, ewaluacja, plan, ADR 0001, README
- etap 1 podzielony na kroki 1.1-1.6
- kodu nie ma, repozytorium git nie jest założone

### Ustalone przez autora
- RAG na Spring AI i PostgreSQL: przepisy i plan posiłków na najbliższe dni
- reranking i mierzona jakość są wymagane, projekt trafi do portfolio
- praca krok po kroku, od prostych rzeczy, z wyjaśnieniem konfiguracji i decyzji
- autor najpierw przegląda dokumentację, dopiero potem ruszamy z kodem

### Zaproponowane, jeszcze niezaakceptowane
- cała treść `docs/architektura.md`, `docs/ewaluacja.md`, `docs/plan.md` i ADR 0001
  poza wymaganiami wymienionymi wyżej
- wersje: Java 25 i Maven (jak w repo `spring-ai` autora, które używa Spring Boot 4.1.0
  i Spring AI 2.0.0), tutaj Spring Boot 4.2 i Spring AI 2.1
- pakiet bazowy `pl.mpospieszynski.mealplanner`

### Otwarte pytania
- modele: płatne API czy lokalnie przez Ollama (potrzebne przed krokiem 1.5)
- język przepisów: polski czy angielski, propozycja: angielski
- źródło przepisów: własne lub z licencją pozwalającą na publikację

### Następny krok: 1.1, pusta aplikacja Spring Boot
Czeka na zgodę autora. Autor wybiera też, czy pisze kod sam, a Claude sprawdza, czy odwrotnie.
- pliki: `pom.xml` z Maven Wrapperem, `MealPlannerApplication`, `application.yml` z samą nazwą
  aplikacji, jeden test podnoszenia kontekstu
- zależności: `spring-boot-starter-webmvc` (REST), `spring-boot-starter-actuator`
  (`/actuator/health`), `spring-boot-starter-webmvc-test` (testy)
- MVC zamiast WebFlux: prostszy kod i debugowanie, wątki wirtualne w razie potrzeby
- jeden moduł, podział pakietami; bez Lomboka, wystarczą rekordy
- sprawdzenie: `./mvnw spring-boot:run`, potem `http://localhost:8080/actuator/health` zwraca `UP`
