# ADR 0006: Wyszukiwanie pełnotekstowe w PostgreSQL 19

Status: przyjęte (2026-12-31)

## Kontekst
Wyszukiwanie po słowach musi rozumieć polską odmianę: "zupę pomidorową" ma znaleźć "zupa pomidorowa".
PostgreSQL 18 nie ma polskiej konfiguracji. W próbie poza aplikacją (26 zapytań z `dev`) nDCG@10 wyniosło
0,490 bez obsługi odmiany i 0,572 z konfiguracją `polish`.

## Rozważane warianty
- PostgreSQL 19: wbudowana konfiguracja `polish`, która obcina końcówki według reguł
- Morfologik w Javie: pełny słownik, ale nowa biblioteka i osobna kolumna z przetworzonym tekstem
- słownik Hunspell w PostgreSQL 18: własny obraz Dockera i niejasna licencja słownika
- pierwsze litery słowa: bez zależności, ale myli słowa o wspólnym początku

## Decyzja
PostgreSQL 19 i konfiguracja `polish`. Szukamy w tytule, składnikach i opisie, w tej kolejności ważności.
Słowa zapytania łączy "lub", kolejność ustala `ts_rank`, a słowa bez treści ("z", "dla") pomija kod.

## Konsekwencje
- plus: bez nowej biblioteki, przepisy i zapytania przetwarza ta sama konfiguracja w bazie
- minus: reguły nie znają form nieregularnych, np. "jajko" i "jajek" mają różne rdzenie
- minus: `ts_rank` nie uwzględnia, że rzadkie słowo znaczy więcej niż częste
- wersja 19 ukazała się 2026-11-19, więc jest młoda; wspierana do listopada 2031
- wersja 19 nie odczyta danych wersji 18, dlatego w `compose.yml` ma osobny wolumen
- jeśli odmiana okaże się wąskim gardłem wyszukiwania hybrydowego, następny do sprawdzenia jest Morfologik
