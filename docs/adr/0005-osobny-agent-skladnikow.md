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
Osobny agent za interfejsem `IngredientRecognizer`, z modelem `claude-opus-5-6`. Autor wybrał go zamiast
tańszego Sonneta 5.6, bo najważniejszy jest brak błędów. We wstępnej próbie oba nie zrobiły błędnych połączeń
(`docs/ewaluacja.md`), pomiaru przez API jeszcze nie było.

Agent sam łączy składniki, gdy wynik nie budzi wątpliwości: model odpowiada `SAME`, wskazany składnik istnieje,
a znane alergeny się nie różnią. Pozostałe wyniki inne niż `NEW` czekają na człowieka. To również decyzja autora.

Używamy samej biblioteki: agent ma własny klucz i nie wystawia ogólnego `ChatModel`, którego użyłyby inne zadania.

## Konsekwencje
- plus: wynik jest zapisany w `ingredient_recognition`, więc za każdą nazwę zwykle płacimy raz
- plus: znana odmiana jest w słowniku i w ogóle nie trafia do modelu
- plus: człowiek zajmuje się tylko wątpliwymi nazwami
- minus: pewna siebie pomyłka modelu połączy składniki bez kontroli, a połączenia nie da się cofnąć;
  dlatego agenta włączamy dopiero, gdy pomiar przez API pokaże 0 błędnych połączeń
- kolumna `ingredient_alias.model` pokazuje, które połączenia zrobił model
- Anthropic przechowuje zapytania do Opusa 5.6 przez 30 dni
- kod nie dowie się o różnicy, gdy alergeny łączonego składnika są nieznane; przejmie on alergeny wskazanego
- kod sprawdza, czy wskazany składnik istnieje; jeśli nie, wynik to "niepewne"
- minus: nowy dostawca, klucz i koszt; do Anthropic trafiają nazwy wszystkich znanych składników
- minus: polecenie rośnie razem z listą składników; do kilkuset nazw to niewielki koszt
- agent jest domyślnie wyłączony, a zapis przepisów nigdy na niego nie czeka
