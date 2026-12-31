# ADR 0005: Osobny agent rozpoznawania składników

Status: przyjęte (2026-12-30), pomiar przez API spełnił próg (2026-12-31)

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
(`docs/ewaluacja.md`), a w pomiarze przez API Opus nie zrobił żadnego na 139 nazw.

Agent sam łączy składniki, gdy wynik nie budzi wątpliwości: model odpowiada `SAME`, wskazany składnik istnieje,
a znane alergeny się nie różnią. Pozostałe wyniki inne niż `NEW` czekają na człowieka. To również decyzja autora.

Używamy samej biblioteki: agent ma własny klucz i nie wystawia ogólnego `ChatModel`, którego użyłyby inne zadania.

## Konsekwencje
- plus: wynik jest zapisany w `ingredient_recognition`, więc za każdą nazwę zwykle płacimy raz
- plus: znana odmiana jest w słowniku i w ogóle nie trafia do modelu
- plus: człowiek zajmuje się tylko wątpliwymi nazwami
- minus: pewna siebie pomyłka modelu połączy składniki bez kontroli, a połączenia nie da się cofnąć;
  0 błędów na 139 nazw nie wyklucza błędów rzadszych niż około 2%
- kolumna `ingredient_alias.model` pokazuje, które połączenia zrobił model
- Anthropic przechowuje zapytania do Opusa 5.6 przez 30 dni
- kod nie dowie się o różnicy, gdy alergeny łączonego składnika są nieznane; przejmie on alergeny wskazanego
- kod sprawdza, czy wskazany składnik istnieje; jeśli nie, wynik to "niepewne"
- minus: nowy dostawca, klucz i koszt; do Anthropic trafiają nazwy wszystkich znanych składników
- minus: polecenie rośnie razem z listą składników; do kilkuset nazw to niewielki koszt
- agent jest domyślnie wyłączony, a zapis przepisów nigdy na niego nie czeka

## Uzupełnienie (2026-12-31, krok 8.6)
Na serwerze agent działa w tle, bez pracy ludzi. Pyta raz o każdy nowy składnik, dopiero gdy ma on szacunek alergenów
(ADR 0012). Połączenie wymaga więc zgody dwóch niezależnych odpowiedzi: agenta i szacunku.
Tańszy Haiku 5.5 nie spełnił progu 0 błędnych połączeń (`docs/ewaluacja.md`), dlatego zostaje Opus.
