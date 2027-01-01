# ADR 0014: wspólne przepisy tylko ze sprawdzonych źródeł

Status: przyjęte (2027-01-01)

## Kontekst
Wspólna baza miała 70 przepisów napisanych przez Claude, których nikt nie ugotował. Autor nie chce proponować takich dań.
Źródła, licencje i pomiary są w [baza-wspolna.md](../baza-wspolna.md).

## Rozważane warianty
| Wariant | Za | Przeciw |
|---|---|---|
| duży import z angielskich zbiorów | tysiące przepisów | tłumaczenie, kubki i uncje, mało polskich dań |
| kolejne przepisy od Claude | bez pytań o prawa | nadal nikt ich nie ugotował |
| e-booki NFZ i blog za zgodą właściciela | po polsku, ugotowane dania | mniej przepisów, potrzebna zgoda i podanie źródła |

## Decyzja
Przepisy pochodzą z e-booków NFZ i z bloga `pysznieczyprzepysznie.pl`. 70 przepisów od Claude znika z aplikacji.
- Import usuwa z bazy wspólne przepisy, których nie ma już w `data/recipes.json`. Gdy plik ma błąd, niczego nie usuwa.
- Stare przepisy zostają w `evaluation/search/recipes.json` wyłącznie jako dane testowe, bo na nich stoją oceny wyszukiwania
  i zapisane wyniki.
- Treść z bloga trafia do repozytorium i na serwer dopiero po potwierdzeniu, że właściciel się zgodził.

## Konsekwencje
- plus: wspólne dania mają źródło, które można wskazać
- minus: do czasu dodania nowych przepisów wspólna baza jest pusta, więc tej zmiany nie wdrażamy osobno
- minus: razem ze starymi przepisami znikają ich oceny; ulubione plany zostają, bo są kopiami (ADR 0013)
- minus: wyniki ewaluacji dotyczą starych przepisów, dopóki nie powstaną oceny dla nowych
