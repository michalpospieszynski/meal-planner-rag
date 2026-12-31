# Rozpoznawanie składników: `claude-haiku-5-5`

Data: 2026-12-31. Tokeny: 385358 wejściowych, 26940 wyjściowych. Koszt: 0,052 USD.

| Zbiór | Rozpoznane odmiany | Rozpoznane nowe | Błędne połączenia | Niepewne | Bez odpowiedzi |
|---|---|---|---|---|---|
| `cases-2.csv` | 30/33 | 34/38 | 0 | 5 | 0 |
| `cases-3.csv` | 25/38 | 48/48 | 0 | 10 | 0 |
| `cases-4.csv` | 13/27 | 23/28 | 0 | 15 | 0 |
| `cases.csv` | 34/37 | 30/31 | 1 | 2 | 0 |

## Odpowiedzi inne niż oczekiwane
| Nazwa | Oczekiwane | Odpowiedź | Wynik |
|---|---|---|---|
| kwaśna śmietana | śmietana | NEW kwaśna śmietana | MISSED |
| kasza gryczana palona | kasza gryczana | NEW  | MISSED |
| korzeń pietruszki | pietruszka | UNCERTAIN pietruszka | UNCERTAIN |
| jogurt owocowy | NOWY | UNCERTAIN jogurt naturalny | UNCERTAIN |
| serek wiejski | NOWY | UNCERTAIN twaróg | UNCERTAIN |
| cukier waniliowy | NOWY | UNCERTAIN cukier | UNCERTAIN |
| sos teriyaki | NOWY | UNCERTAIN sos sojowy | UNCERTAIN |
| sól morska | sól | NEW sól | MISSED |
| sól morska drobnoziarnista | sól | UNCERTAIN sól | UNCERTAIN |
| pieprz czarny mielony | pieprz | UNCERTAIN pieprz | UNCERTAIN |
| świeżo mielony pieprz | pieprz | UNCERTAIN pieprz | UNCERTAIN |
| mąka pszenna tortowa | mąka pszenna | UNCERTAIN mąka pszenna | UNCERTAIN |
| roztopione masło | masło | UNCERTAIN masło | UNCERTAIN |
| śmietanka 30% | śmietanka | UNCERTAIN śmietanka | UNCERTAIN |
| młode ziemniaki | ziemniaki | UNCERTAIN ziemniaki | UNCERTAIN |
| oliwa extra virgin | oliwa z oliwek | UNCERTAIN oliwa z oliwek | UNCERTAIN |
| makaron spaghetti | makaron pszenny | UNCERTAIN makaron pszenny | UNCERTAIN |
| starta marchewka | marchew | NEW marchew | MISSED |
| cynamon mielony | cynamon | NEW cynamon mielony | MISSED |
| twaróg chudy | twaróg | UNCERTAIN twaróg | UNCERTAIN |
| cukier drobny | cukier | UNCERTAIN cukier | UNCERTAIN |
| cukier biały drobnoziarnisty | cukier | UNCERTAIN cukier | UNCERTAIN |
| drobna sól himalajska | sól | NEW null | MISSED |
| mąka pszenna typ 650 | mąka pszenna | UNCERTAIN mąka pszenna | UNCERTAIN |
| mąka pszenna luksusowa | mąka pszenna | UNCERTAIN mąka pszenna | UNCERTAIN |
| makaron penne | makaron pszenny | UNCERTAIN makaron pszenny | UNCERTAIN |
| makaron świderki | makaron pszenny | UNCERTAIN makaron pszenny | UNCERTAIN |
| kmin rzymski mielony | kumin | NEW null | MISSED |
| śmietanka kremówka 36% | śmietanka | UNCERTAIN śmietanka | UNCERTAIN |
| tarty ser żółty | ser żółty | NEW null | MISSED |
| uprażony sezam | sezam | UNCERTAIN sezam | UNCERTAIN |
| suszone oregano | oregano | NEW oregano | MISSED |
| obrane ziemniaki | ziemniaki | UNCERTAIN ziemniaki | UNCERTAIN |
| sparzona cytryna | cytryna | UNCERTAIN cytryna | UNCERTAIN |
| cukier kokosowy | NOWY | UNCERTAIN cukier brązowy | UNCERTAIN |
| pieprz ziołowy | NOWY | UNCERTAIN pieprz | UNCERTAIN |
| burger sojowy | NOWY | UNCERTAIN tofu | UNCERTAIN |
| pasta miso | NOWY | UNCERTAIN sos sojowy | UNCERTAIN |
| kwas chlebowy | NOWY | UNCERTAIN chleb żytni | UNCERTAIN |
| biały ser | twaróg | UNCERTAIN twaróg | UNCERTAIN |
| sok z cytryny | cytryna | NEW cytryna | MISSED |
| cebula czerwona | cebula | UNCERTAIN cebula | UNCERTAIN |
| pomidorki koktajlowe | NOWY | SAME pomidor | WRONG_MERGE |
