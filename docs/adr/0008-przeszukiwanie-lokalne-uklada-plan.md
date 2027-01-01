# ADR 0008: Plan układa przeszukiwanie lokalne

Status: przyjęte (2026-12-31)

## Kontekst
Algorytm wybiera przepisy spośród znalezionych (ADR 0002) tak, żeby po zakupie całych opakowań zostało jak najmniej
resztek. Na 3 dni po 3 posiłki z 60 przepisów są miliardy kombinacji, więc nie da się sprawdzić wszystkich.
Cen jeszcze nie mamy.

Próba na naszych danych (`evaluation/planning-sample/run.py`): 2 osoby, produkty z Lidla, przepisy bez powtórzeń.
Liczby to resztki produktów nietrwałych w opakowaniach, np. pół kostki fety i ćwierć litra mleka to 0,75.

| Plan | Losowy | Zachłanny | Lokalne, 30 startów | Lokalne, 1000 startów | Optimum |
|---|---|---|---|---|---|
| 1 dzień, 3 posiłki | 6,81 | 2,43 | 2,36 | 2,36 | 2,36 |
| 4 dni, same obiady | 8,41 | 3,62 | 3,46 | 3,46 | 3,46 |
| 2 dni, 3 posiłki, wegetariańskie | 10,64 | 4,17 | 3,39-3,61 | 3,39 | 3,39 |
| 3 dni, 3 posiłki | 13,32 | 6,57 | 3,19-4,01 | 3,19 | nieznane |
| 3 dni, 3 posiłki, wegetariańskie | 12,96 | 5,19 | 4,27-4,72 | 4,27 | nieznane |
| 7 dni, 3 posiłki | 18,48 | 8,96 | 5,76-6,00 | 5,21-5,59 | nieznane |

1000 startów trwa w Pythonie od 0,2 do 2,4 s.

## Rozważane warianty
- zachłanny: po kolei dobiera przepis, po którym zostaje najmniej resztek; najprostszy, ale na 3 dni zostawia dwa razy więcej
- przeszukiwanie lokalne z wieloma startami: układa plan, potem wymienia po jednym przepisie, dopóki resztki maleją,
  i powtarza to od losowych planów
- solver programowania całkowitego (np. OR-Tools): może udowodnić optimum, ale to biblioteka z kodem natywnym,
  a każdą regułę trzeba zapisać jako równania liniowe
- Timefold Solver: gotowa biblioteka Javy do planowania; pasuje, ale wprowadza własny model i konfigurację,
  a nasz problem jest mały

## Decyzja
Przeszukiwanie lokalne z wieloma startami, własny kod w Javie, bez nowej zależności. Pierwszy start to plan zachłanny,
a kolejne są losowe ze stałym ziarnem, więc te same dane dają ten sam plan.
Twarde ograniczenia są sprawdzane przed wyborem: algorytm dostaje tylko przepisy po filtrze SQL.
Do czasu, gdy będą ceny, resztki liczymy w opakowaniach. Potem zmieni się tylko funkcja kosztu na złotówki.

## Konsekwencje
- plus: w trzech przypadkach, które dało się sprawdzić dokładnie, wynik był równy optimum
- plus: nowa reguła, np. różnorodność, to dodatkowy składnik kosztu, a nie zmiana algorytmu
- minus: nie ma dowodu, że plan jest najlepszy; przy 7 dniach wynik zależy od ziarna (5,21-5,59)
- minus: samo zmniejszanie resztek daje monotonny plan: najlepszy na 3 dni zużywa 5 puszek pomidorów i zawiera zupę
  pomidorową, dwa razy spaghetti i klopsiki w sosie pomidorowym; reguła różnorodności jest potrzebna już w 5.2
- od 2027-01-01 reguła różnorodności jest karą, a nie zakazem: plan z powtórzonym składnikiem jest lepszy niż odmowa,
  ale strona wymienia takie składniki; powtórzony przepis nadal odrzuca plan
- resztki w opakowaniach traktują tak samo pół kapusty i pół opakowania łososia, dlatego ceny nadal są potrzebne
- do Timefold wrócimy, jeśli reguł będzie dużo albo plany będą dłuższe
