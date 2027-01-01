# Plan

## Etap 0. Decyzje
- [x] rozstrzygać otwarte decyzje z `zalozenia.md`, gdy stają się potrzebne (modele: przed 1.5)
- [x] zaakceptować architekturę

## Etap 1. Szkielet, krok po kroku
- [x] 1.1 pusta aplikacja Spring Boot, która wstaje (bez bazy i bez AI)
- [x] 1.2 PostgreSQL z pgvector w Docker Compose, połączenie z aplikacją
- [x] 1.3 Flyway i pierwsza migracja: tabela `recipe`, testy na Testcontainers
- [x] 1.4 zapis i odczyt przepisu przez REST
- [x] 1.5a embedding liczony i zapisywany razem z przepisem (ADR 0004)
- [x] 1.5b najprostsze wyszukiwanie wektorowe
- [x] 1.6 CI (plik scalony)
- [x] pierwsze zielone CI: gałąź `main` po kroku 3.3 (2026-12-30)

Gotowe, gdy: świeży klon wstaje według krótkiej instrukcji, CI jest zielone,
a autor potrafi wyjaśnić każdą linię konfiguracji.

## Etap 2. Przepisy i produkty
- [x] 2.1 składniki z ilościami i alergenami w modelu danych i REST
- [x] 2.2 lista składników i uzupełnianie alergenów przez REST
- [x] 2.3 słownik odmian nazw i łączenie składników
- [x] 2.4a pomiar, czy model językowy rozpoznaje odmiany (`docs/ewaluacja.md`)
- [x] 2.4b pomiar Opusa 5.6 przez API, także na nowych nazwach; próg: 0 błędnych połączeń, wynik: 0 na 139
- [x] 2.4c osobny agent składników z własnym modelem (ADR 0005), wyłączony do czasu pomiaru 2.4b
- [x] 2.5 import z pliku JSON bez duplikatów, próbka 10 przepisów
- [x] 2.6 ponowne indeksowanie tylko zmienionych przepisów; składniki w embeddingu sprawdzone i odrzucone
- [x] 2.7 alergeny składników z pliku `data/ingredients.json`, sprawdzanego przez autora w PR
- [x] 2.8 25 kolejnych przepisów, razem 35
- [x] 2.9 kolejne 25 przepisów, razem 60
- [x] 2.10 katalog produktów z Lidla i Biedronki: 60 prawdziwych, 108 szacunków, bez cen
- [x] 2.11 waga sztuki; każdą ilość z przepisów da się przeliczyć na opakowania w obu sklepach
- [ ] ceny produktów (do tego czasu plan liczy resztki w opakowaniach, ADR 0008)

Gotowe, gdy: ponowny import nie tworzy duplikatów, każdy posiłek ma pasujące przepisy, a ilości
ze wszystkich przepisów dają się przeliczyć na opakowania produktów.

## Etap 3. Zbiór testowy i punkt odniesienia
- [x] 3.1 50 ocenionych zapytań (`evaluation/search/`)
- [x] 3.2 polecenie, które liczy metryki i tworzy raport; zmierzony wariant B z `bge-m3`
- [x] 3.3 modele `bge-m3` i `qwen3-embedding:0.6b`, tekst ze składnikami i bez: bez istotnej różnicy
- [x] 3.4 zmierzony wariant A (pełnotekstowy) na PostgreSQL 19 (ADR 0006)

Gotowe, gdy: jedna komenda generuje raport. Celowo przed rozbudową, żeby widzieć efekt zmian.

## Etap 4. Wyszukiwanie hybrydowe i reranking
- [x] 4.1 filtry SQL: alergeny, składniki, czas, posiłek; ostrzeżenie przy alergenach zależnych od producenta
- [x] 4.1b grupy składników (np. mięso, nabiał, sery) i diety: wegetariańska, wegańska
- [x] 4.2 RRF i pomiar wariantu C: na `dev` bez różnicy wobec wektorów, więc domyślne zostają wektory
- [x] 4.3 pierwszy reranker (`d1:3b` przez Ollamę) i pomiar wariantu D; domyślnie wyłączony
- [x] 4.4 drugi reranker (`polish-reranker-roberta-v3`), pomiar wariantu E, wybór w ADR 0007: domyślnie bez rerankera

Gotowe, gdy: tabela porównawcza jest wypełniona, a wybór wynika z danych.

## Etap 5. Planowanie posiłków
Najpierw algorytm bez modelu, z parametrami podanymi wprost. Model dochodzi na końcu (ADR 0002).
- [x] 5.1 wybór algorytmu: przeszukiwanie lokalne z wieloma startami (ADR 0008)
- [x] 5.2a algorytm: przepisy, porcje, opakowania, najmniejsze resztki, reguła różnorodności
- [x] 5.2b `POST /api/plans`: kandydaci z wyszukiwania, plan dla każdego sklepu, wybór tego z mniejszymi resztkami
- [x] 5.2c dopasowanie do zapytania w koszcie planu (`mealplanner.planning.position-cost`)
- [x] 5.3 podział na dwa sklepy tylko z konieczności
- [x] 5.4 lista zakupów, resztki, spiżarnia (zapasy podawane w prośbie; zapis w bazie po dodaniu kont)
- [x] 5.5a pomiar małych modeli przez Ollamę: odczyt prośby po polsku i czas bez karty graficznej (opis planu zmierzymy w 5.6)
- [x] 5.5 model odczytuje prośbę: dni, posiłki (domyślnie cały dzień), liczba osób, ograniczenia
- [x] 5.6 model opisuje plan, kod sprawdza opis, ponowienia
- [x] 5.7 wymiana pojedynczego posiłku z ponownym przeliczeniem zakupów, lista produktów wspólnych dla kilku dań

Gotowe, gdy: zero naruszeń twardych ograniczeń i zero zbędnych podziałów na dwa sklepy
na zbiorze testowym, a procent resztek jest zmierzony.

## Etap 5b. Wartości odżywcze
To szacunki, a nie porada dietetyczna.
- [x] 5b.1 źródło danych: USDA FoodData Central (CC0), dwa składniki z etykiet; dopasowanie w `data/nutrition.json`
- [x] 5b.2 kalorie, białko, tłuszcze, węglowodany i błonnik na 100 g składnika, dla przepisu i dla dnia planu na osobę
- [x] 5b.3 opcjonalny cel dzienny: porcje dopasowane do energii i kolejny koszt w algorytmie; pomiar, ile resztek kosztuje lepsze zbilansowanie
- [x] 5b.4 osiem witamin i składników mineralnych przy dniu planu, tylko informacyjnie

**Gotowe, gdy:** każdy składnik ma wartości ze wskazanym źródłem, a odchylenie od celu jest zmierzone razem z resztkami.

## Etap 5c. Strona czatu do testów lokalnych
Przed 5b.4 i kontami, żeby autor mógł sam wypróbować to, co już działa.
- [x] strona pod `/`: prośba zdaniem, sprawdzenie odczytu, plan z zakupami, wymiana posiłku

- [x] 5d osobny cel kalorii każdej osoby i odczyt celów ze zdania (uwaga autora z prób)
- [x] porcja do 2,0 zamiast 1,5, żeby częściej sięgać celów około 2500 kcal
- [x] 5e przekąska jako czwarty posiłek, tylko na życzenie, i 10 przepisów na przekąski

**Gotowe, gdy:** cały scenariusz da się przejść w przeglądarce na przykładowych przepisach.

## Etap 6. Konta i dane użytkownika
- [x] 6.1a: logowanie przez Auth0 (ADR 0009), nowe konto czeka na zatwierdzenie i niczego nie widzi
- [x] 6.1b: ekran administratora: zatwierdzenie, odrzucenie i odebranie dostępu
- [x] 6.2: właściciel przepisu, filtr użytkownika w każdym zapytaniu o przepisy
- [x] 6.4a: zapisane preferencje, widoczne tylko dla właściciela; alergeny za osobną zgodą
- [x] 6.3: zmiana alergenów, grup i odmian składnika oraz rozpoznawanie składników tylko dla administratora
- [x] 6.4b: usuwanie konta z danymi
- [x] 6.5a: ocena dania na plus lub minus zapisana przy koncie (życzenie autora)
- [x] 6.5b: częstsze proponowanie lubianych dań, z pomiarem (sposób działania: `zalozenia.md`, decyzja 15)
- [x] 6.6: redesign strony przed etapem 7 (życzenie autora)

Gotowe, gdy: testy potwierdzają, że użytkownik nie zobaczy cudzych przepisów ani preferencji.

## Etap 7. Przepis ze zdjęcia, PDF lub linku
- [x] 7.1: tekst przepisu zamieniony na pola, wykrywanie braków, zbiór testowy tekstów i pomiar
- [x] 7.2: link do strony: bezpieczne pobranie, dane schema.org/Recipe, a gdy ich brak, tekst strony i model; prawdziwe strony w zbiorze testowym
- [x] 7.3: zdjęcie i PDF, także kilka przepisów na jednym zdjęciu; prawdziwe i udawane zdjęcia, skany i PDF-y w zbiorze testowym
- [x] 7.4: prosty ekran: dodanie pliku lub linku, pytania o braki, poprawki i zatwierdzenie; zdjęcie widoczne obok
  odczytanego przepisu, bo tylko człowiek wykryje pomyloną literę lub cyfrę
- [x] 7.5: składniki spoza katalogu produktów; przepis z takim składnikiem nie znika z planów (decyzja autora)
- [x] 7.6: dania dodane przez użytkownika mają w planie premię podobną do polubionych; użytkownik może też wybrać plan
  tylko z własnych dań (decyzja autora). Wybór „tylko moje” egzekwuje SQL, a gdy dań jest za mało, plan mówi o tym
  wprost, zamiast po cichu dobierać wspólne. Wielkość premii ustali pomiar

Gotowe, gdy: jakość odczytu jest zmierzona, a żaden przepis nie trafia do bazy bez zatwierdzenia.

## Etap 8. Aplikacja na telefon
- [x] 8.1: instalacja strony na telefonie: manifest i ikony (na życzenie autora wcześniej niż reszta etapu)
- [x] PWA: logowanie, prośba o plan, plan z listą zakupów, preferencje
- [x] dodawanie przepisu aparatem lub z pliku
- [x] 8.2: na życzenie PDF z listą zakupów do wydruku, z podziałem na sklepy; tworzy go serwer (decyzja autora)
- [x] 8.3: próba na telefonie autora (Android)
- [x] 8.4: nowe składniki z przepisów uzupełnia w tle model (decyzja autora, ADR 0012)
- [x] 8.5: brakujący czas i porcje szacuje model, a z zakresu ilości powstaje jedna liczba (decyzja autora)
- [x] 8.6: agent łączy w tle nowe nazwy ze znanymi składnikami (decyzja autora, ADR 0005)
- [x] 8.7: ilości, których kod nie przeliczy, szacuje model (decyzja autora)

Gotowe, gdy: oba scenariusze, plan i dodanie przepisu, działają na prawdziwym telefonie.

## Etap 9. Jakość produkcyjna
- [x] 9.1: dzienny limit zapytań na użytkownika; limit rozmiaru plików (10 MB) jest od etapu 7
- [x] 9.2: plan mimo awarii rerankera i wyszukiwania wektorowego, limity czasu
- [x] 9.3: testy na prompt injection w treści przepisu, także na stronie i w dodanym pliku
- [x] 9.4: koszt, czas i błędy wywołań modeli w bazie i na ekranie administratora

Gotowe, gdy: awaria rerankera obniża jakość, ale nie blokuje odpowiedzi.

## Etap 10. Wdrożenie na VPS (ADR 0003)
- [ ] wybór dostawcy i rozmiaru serwera, zabezpieczenie serwera, HTTPS
- [x] 10.1: obraz Dockera i ręcznie uruchamiane wdrożenie z GitHub Actions (ADR 0010)
- [x] 10.1b: pierwsze wdrożenie i polityka prywatności
- [x] 10.1c: Haiku 5.5 na serwerze zamiast gemmy, która nie mieści się w pamięci (ADR 0011)
- [x] 10.1d: e-mail do administratora, gdy nowe konto czeka na zatwierdzenie (życzenie autora)
- [ ] kopie bazy poza serwerem i próbne odtworzenie (odłożone 2027-01-01)
- [ ] 10.2: alerty: niedostępna strona, błędy modeli, miejsce na dysku (odłożone 2027-01-01)
- [x] 10.3a: nagłówek `Content-Security-Policy`
- [ ] 10.3b: przegląd ustawień serwera: SSH, zapora, aktualizacje (odłożone 2027-01-01; polecenie jest w `wdrozenie.md`)

Gotowe, gdy: aplikacja działa zdalnie po HTTPS, a baza została odtworzona z kopii na próbę.

## Etap 11. Portfolio
- [x] 11.1: README z wynikami, diagramem i ograniczeniami; opis API w `api.md`
- [x] 11.2: krótkie nagranie na danych testowych
- [x] 11.3a: uruchomienie od zera według README, przegląd historii, adres administratora poza logami
- [x] 11.3b: licencja MIT i usunięcie starych logów wdrożeń
- [x] 11.3c: upublicznienie repozytorium i opis projektu na stronie autora

Gotowe, gdy: obca osoba uruchomi projekt i zrozumie decyzje bez pytania autora.

## Etap 12. Ulubione plany (życzenie autora)
- [x] 12.1: zapis, lista, odczyt i usuwanie planu w bazie i API (ADR 0013)
- [x] 12.2: serduszko przy planie, zakładka „Ulubione”, polityka prywatności

Gotowe, gdy: plan zapisany jednym dotknięciem da się otworzyć i usunąć na telefonie, a cudzego nikt nie zobaczy.

## Etap 13. Wspólna baza (ADR 0014)
Źródła i pomiary: [baza-wspolna.md](baza-wspolna.md).
- [x] 13.1: przepisy od Claude poza aplikacją; import usuwa wspólne przepisy, których nie ma w pliku
- [ ] 13.2: źródło i licencja przy przepisie: baza, import, strona
- [ ] 13.3: próba na 30 przepisach z wiosennego e-booka NFZ, z brakującymi składnikami i produktami
- [ ] 13.4: przepisy z bloga, po potwierdzeniu zgody właściciela
- [ ] 13.5: druga opinia o alergenach, różnice rozstrzyga autor
- [ ] 13.6: oceny wyszukiwania dla nowych przepisów i nowy pomiar
- [ ] 13.7: wspólna ocena z kciuków

Gotowe, gdy: każdy wspólny przepis ma źródło, każdy składnik ma alergeny z dwóch źródeł, a wyniki na nowej bazie są zapisane.
