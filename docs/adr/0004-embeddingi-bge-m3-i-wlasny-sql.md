# ADR 0004: Embeddingi z bge-m3 i własny SQL

Status: przyjęte (2026-12-30)

## Kontekst
Potrzebny jest model embeddingów, który działa lokalnie i radzi sobie z językiem polskim,
oraz miejsce na wektory, które pozwoli filtrować przepisy po alergenach, czasie i właścicielu.

## Rozważane warianty
- Model: `bge-m3` (1,2 GB, licencja MIT, zapytania bez dopisków) albo `qwen3-embedding:0.6b`
  (639 MB, wyższy ogólny wynik wielojęzyczny według autorów, zalecany dopisek do zapytań).
  Strony obu modeli nie podają wyników dla polskiego.
- Zapis: gotowy `PgVectorStore` ze Spring AI albo własna tabela i SQL.

## Decyzja
Na start `bge-m3` przez Ollamę oraz własna tabela `recipe_embedding` i SQL.

## Konsekwencje
- plus: wyszukiwanie po znaczeniu i twarde filtry w jednym zapytaniu, bez kopiowania danych do JSON
- plus: oba modele mają 1024 wymiary, więc zmiana nie wymaga migracji, tylko przeliczenia wektorów
- minus: sami piszemy zapis i wyszukiwanie wektorów
- zapis przepisu wymaga działającego modelu; przy awarii API zwraca 503 i nic nie zapisuje
- porównanie na polskim zbiorze testowym (krok 3.3, `docs/ewaluacja.md`) nie wykazało istotnej różnicy,
  więc `bge-m3` zostaje; do sprawdzenia ponownie, gdy przepisów będzie znacznie więcej
- szybkość `bge-m3` na VPS bez GPU trzeba zmierzyć przed wdrożeniem
