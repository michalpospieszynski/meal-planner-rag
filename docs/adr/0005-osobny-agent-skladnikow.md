# ADR 0005: Osobny agent rozpoznawania składników

Status: przyjęte (2026-12-30), włączenie agenta zależy od pomiaru przez API

## Kontekst
Ten sam składnik ma wiele nazw. Darmowe modele lokalne robiły 2 i 5 błędnych połączeń na 68 nazw
(`docs/ewaluacja.md`), co autor uznał za nieakceptowalne. Błędne połączenie miesza produkty, a nie da się go cofnąć.

## Rozważane warianty
- jeden model do wszystkich zadań: prostszy, ale albo za słaby do składników, albo za drogi do reszty
- osobny agent z dużym modelem online, inne zadania na tańszych modelach
- starter Anthropic ze Spring AI albo sama biblioteka `spring-ai-anthropic` i własna konfiguracja

## Decyzja
Osobny agent za interfejsem `IngredientRecognizer`, na start z modelem `claude-sonnet-5-6`. Jest najtańszym
modelem, który we wstępnej próbie nie zrobił błędnych połączeń. Gdy się pomyli w pomiarze przez API, sprawdzamy większy.
Używamy samej biblioteki: agent ma własny klucz i nie wystawia ogólnego `ChatModel`, którego użyłyby inne zadania.

## Konsekwencje
- plus: wynik jest zapisany w `ingredient_recognition`, więc za każdą nazwę zwykle płacimy raz
- plus: znana odmiana jest w słowniku i w ogóle nie trafia do modelu
- agent tylko podpowiada, połączenie zatwierdza człowiek, a kod odmawia przy różnych znanych alergenach
- kod nie dowie się o różnicy, gdy alergeny łączonego składnika są nieznane; przejmie on alergeny wskazanego
- kod sprawdza, czy wskazany składnik istnieje; jeśli nie, wynik to "niepewne"
- minus: nowy dostawca, klucz i koszt; do Anthropic trafiają nazwy wszystkich znanych składników
- minus: polecenie rośnie razem z listą składników; do kilkuset nazw to niewielki koszt
- agent jest domyślnie wyłączony, a zapis przepisów nigdy na niego nie czeka
