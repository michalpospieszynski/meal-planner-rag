# ADR 0014: wspólne przepisy serwera poza repozytorium

Status: przyjęte (2027-01-01)

## Kontekst
Serwer wczytywał `data/recipes.json`, czyli 70 przepisów napisanych przez Claude, których nikt nie ugotował.
Autor nie chce ich proponować użytkownikom. Repozytorium jest publiczne, a projekt ma się dać uruchomić i zmierzyć bez danych serwera.

## Rozważane warianty
| Wariant | Za | Przeciw |
|---|---|---|
| jeden plik w repozytorium | proste wdrożenie | publiczne są wszystkie przepisy serwera, a zmiana danych psuje testy i ewaluację |
| wgrywanie pliku na ekranie administratora | bez SSH | nowy ekran, a embeddingi kilkuset przepisów liczą się za długo na jedno żądanie |
| plik na serwerze, wczytywany przy wdrożeniu | dane i kod rozdzielone, mało kodu | plik trzeba wgrać ręcznie i samemu zadbać o kopię |

## Decyzja
Wdrożenie wczytuje `private/recipes.json` z katalogu aplikacji na serwerze. Format jest taki sam jak w `data/recipes.json`.
- Bez tego pliku wdrożenie się zatrzymuje, zanim cokolwiek zmieni w bazie i działającej aplikacji. Przepisy testowe
  nigdy nie trafiają więc na serwer.
- Import usuwa wspólne przepisy, których nie ma w pliku. Gdy plik ma błąd, niczego nie usuwa.
- `data/recipes.json` służy tylko do uruchomienia lokalnego, testów i ewaluacji.

## Konsekwencje
- plus: przepisy serwera można zmienić bez zmian w kodzie, a wyniki ewaluacji zostają powtarzalne
- minus: log wdrożenia jest publiczny, więc import podaje w nim same liczby, a nazwy tylko na poziomie `debug`
- minus: wyniki ewaluacji dotyczą przepisów testowych, a nie tych z serwera
- minus: razem z usuniętym przepisem znikają jego oceny; ulubione plany zostają, bo są kopiami (ADR 0013)
