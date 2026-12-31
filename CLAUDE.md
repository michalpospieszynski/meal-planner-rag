# meal-planner-rag

RAG, który przechowuje przepisy i proponuje z nich plan posiłków na najbliższe dni.
Projekt do portfolio: liczy się jakość architektury i zmierzone wyniki, nie liczba funkcji.

## Stan
Etap 8 (aplikacja na telefon) ukończony, następny jest etap 9: jakość produkcyjna. Aktualny krok i zadania: `docs/plan.md`.

Na początku sesji przeczytaj `docs/dziennik.md`: ustalenia, otwarte pytania i następny krok.
Na końcu sesji dopisz tam wpis. Propozycji nie traktuj jak decyzji, dopóki autor ich nie przyjmie.

## Dokumenty
- `docs/dziennik.md` - przebieg prac i punkt wznowienia
- `docs/zalozenia.md` - cel, zakres, otwarte decyzje
- `docs/architektura.md` - przepływ, model danych, moduły
- `docs/ewaluacja.md` - jak mierzymy jakość
- `docs/plan.md` - etapy i kryteria ukończenia
- `docs/adr/` - decyzje architektoniczne

## Stack
Java 25, Maven, Spring Boot 4.2, Spring AI 2.1, PostgreSQL + pgvector, Flyway, Testcontainers.
Spring AI szybko się zmienia: przed użyciem API sprawdź dokumentację 2.1, nie polegaj na pamięci.

## Sposób pracy
Autor chce uczestniczyć w każdym kroku i rozumieć wszystkie konfiguracje i decyzje.
- Jeden mały krok naraz, od najprostszej działającej wersji.
- Przed kodem: co robimy, po co, jakie są alternatywy. Potem czekaj na zgodę.
- Każdą nową zależność i właściwość konfiguracji wyjaśnij. Nie dodawaj niczego na zapas.
- Kod pisze Claude. Każdy krok to osobna gałąź i mały pull request, który przegląda i scala autor.
- Po kroku: jak go samodzielnie uruchomić i sprawdzić. Następny krok dopiero po scaleniu PR.

## Zasady
1. Twarde ograniczenia (alergeny, wykluczenia, czas) egzekwuje SQL i kod, nigdy sam prompt.
2. Przepisy do planu wybiera algorytm, wyłącznie spośród zwróconych przez wyszukiwanie. Model tylko
   opisuje gotowy plan, a kod sprawdza, czy opis odwołuje się wyłącznie do ID z planu (ADR 0002).
3. Każda zmiana w retrievalu, rerankingu lub prompcie wymaga uruchomienia ewaluacji i zapisania wyniku.
4. Do README trafiają tylko liczby z faktycznego uruchomienia ewaluacji.
5. Reranker i modele są za interfejsami, żeby dało się je porównać i wyłączyć konfiguracją.
6. Istotna decyzja = krótki ADR.
7. Klucze API tylko w zmiennych środowiskowych.
8. Nie zaczynaj kolejnego etapu, dopóki kryteria bieżącego nie są spełnione.
