# ADR 0007: Reranker domyślnie wyłączony

Status: przyjęte (2026-12-31)

## Kontekst
Reranker czyta zapytanie razem z przepisem i porządkuje 20 kandydatów z wyszukiwania. Porównaliśmy dwa modele
za interfejsem `RecipeReranker`, na tym samym tekście przepisu. Wariant wybieramy na części `dev`.

| | bez rerankera (RRF) | `d1:3b` (Ollama) | `polish-reranker-roberta-v3` (TEI) |
|---|---|---|---|
| nDCG@10 `dev` | 0,785 | 0,833 | 0,828 |
| nDCG@10 `test` | 0,827 | 0,863 | 0,818 |
| zysk na `dev` wobec RRF | - | 0,048 (od -0,004 do 0,103) | 0,042 (od -0,037 do 0,124) |
| całe zapytanie, p95 | 28 ms | 1360 ms na RTX 3060 | 3964 ms na procesorze (i9-12900K) |
| 20 ocen na procesorze | - | około 34 s | około 2,4 s |

Pomiar po dodaniu 10 przekąsek (krok 5e, 70 przepisów) potwierdza decyzję: zysk na `dev` to 0,024 (od -0,035 do 0,084)
i 0,027 (od -0,052 do 0,109).

## Rozważane warianty
- włączyć `d1:3b`: najlepszy wynik, ale poprawa nie jest wykazana, a bez karty graficznej jest nieużywalny
- włączyć `polish-reranker-roberta-v3`: szybszy na procesorze, ale na `test` nie pomaga i wymaga osobnej usługi
- zostawić oba wyłączone i włączać konfiguracją

## Decyzja
Reranker jest domyślnie wyłączony, a domyślne wyszukiwanie to nadal wektory z filtrem SQL.
Gdy jest karta graficzna i liczy się jakość, używamy `d1:3b` (profil `rerank`). Drugi reranker zostaje do porównań.

## Konsekwencje
- plus: wyszukiwanie trwa około 30 ms i działa na VPS bez karty graficznej
- minus: zapytania nieprecyzyjne pozostają słabe (nDCG@10 0,167, z `d1:3b` 0,381)
- oba rerankery pogarszają zapytania z negacją (z 0,960 do 0,914 i 0,894)
- wracamy do decyzji, gdy zbiór `dev` będzie większy, serwer dostanie kartę graficzną albo plan posiłków
  okaże się zły przez kolejność wyszukiwania
- licencje: `d1` (LFM 1.0) wyklucza użycie komercyjne przez firmy z przychodem od 10 mln USD rocznie,
  a polski reranker ma warunki Gemma z listą zakazanych zastosowań
