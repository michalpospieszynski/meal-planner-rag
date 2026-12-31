# ADR 0011: Claude Haiku 5.5 jako model językowy na serwerze

Status: proponowane (2026-12-31)

## Kontekst
Model językowy ma dwa zadania: odczytuje prośbę i opisuje gotowy plan. Przepisy wybiera algorytm (ADR 0002).
Lokalny `gemma4:e4b` nie mieści się w pamięci serwera (7,6 GB), więc na serwerze żadna prośba nie działała.

## Rozważane warianty
| Wariant | Za | Przeciw |
|---|---|---|
| Claude Haiku 5.5 przez API | najlepszy wynik pomiaru, około 1 s na odczyt, serwer bez zmian | płatny, treść prośby trafia do Anthropic |
| mniejszy model na serwerze, `qwen3.5:4b` | bez opłat, dane zostają na serwerze | w pierwszym pomiarze słabszy (31/40), prędkość bez karty graficznej nieznana |
| serwer z większą pamięcią | gemma się zmieści | wyższy abonament, a na procesorze nadal może być za wolno |

## Decyzja
Na serwerze Haiku 5.5, lokalnie nadal darmowa gemma. Wybiera to `mealplanner.language-model.provider`.
Wyszukiwanie zostaje na `bge-m3` na serwerze. Agent składników (ADR 0005) nadal jest wyłączony.

## Konsekwencje
- plus: lepszy odczyt i mniej planów bez opisu niż z gemmą (`docs/ewaluacja.md`)
- koszt zmierzony: około 0,0008 USD za prośbę razem z opisem planu, czyli niecały dolar za 1000 planów
- minus: prośba może zawierać informację o alergii, więc mówi o tym strona i polityka prywatności; danych konta
  i zapisanych preferencji Anthropic nie dostaje
- minus: aplikacja zależy od zewnętrznej usługi; gdy nie działa, prośby nie da się odczytać
- nie ma jeszcze limitu próśb na użytkownika (etap 9), więc przed niespodzianką chroni zatwierdzanie kont i limit
  wydatków ustawiony w Anthropic
