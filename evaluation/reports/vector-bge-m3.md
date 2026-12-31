# Wyszukiwanie wektorowe

Plik tworzy profil `evaluate`, nie edytuj go ręcznie. Opis miar: `docs/ewaluacja.md`.

- data: 2026-12-31, commit: a3aa2a4
- model embeddingów: `bge-m3`
- wektor przepisu obejmuje: tytuł i opis
- tekst przed zapytaniem: brak
- czas całego zapytania: p50 26 ms, p95 32 ms

## Wyniki
| Zapytania | Liczba | Recall@20 | nDCG@10 | MRR@10 |
|---|---|---|---|---|
| część `test` (do raportu) | 18 | 0,831 | 0,622 | 0,612 |
| część `dev` (do ulepszania) | 26 | 0,750 | 0,608 | 0,645 |
| wszystkie: proste | 14 | 0,962 | 0,973 | 1,000 |
| wszystkie: z kilkoma warunkami | 14 | 0,888 | 0,641 | 0,593 |
| wszystkie: z negacją | 8 | 0,760 | 0,414 | 0,367 |
| wszystkie: nieprecyzyjne | 8 | 0,311 | 0,137 | 0,319 |

## Punkty najlepszego wyniku
Pokazują, czy po samych punktach da się poznać, że nie mamy pasującego przepisu. 0 oznacza brak wyników.
Skala zależy od sposobu wyszukiwania, więc nie porównuj jej między raportami.

| Zapytania z `dev` | Najniższe | Mediana | Najwyższe |
|---|---|---|---|
| z pasującym przepisem | 0,450 | 0,551 | 0,691 |
| bez pasującego przepisu | 0,321 | 0,438 | 0,464 |

## Zapytania z części `dev`
Szczegółów części `test` celowo nie ma, żeby niczego pod nią nie stroić.

| Zapytanie | Recall@20 | nDCG@10 | Pierwsze trzy wyniki (ocena) |
|---|---|---|---|
| zupa pomidorowa | 1,00 | 1,00 | zupa-pomidorowa-z-ryzem (3), zupa-z-czerwonej-soczewicy (1), szakszuka (0) |
| naleśniki | 1,00 | 1,00 | nalesniki-z-twarogiem (3), placuszki-bananowe (1), zupa-krem-z-brokulow (0) |
| kurczak | 1,00 | 1,00 | kurczak-pieczony-z-warzywami (3), tortilla-z-kurczakiem (3), kurczak-z-ryzem-i-brokulem (3) |
| danie z łososiem | 1,00 | 1,00 | makaron-z-lososiem-i-szpinakiem (3), losos-pieczony-z-ryzem (3), dorsz-w-pomidorach (1) |
| sałatka | 0,83 | 0,95 | salatka-z-pieczona-dynia (3), salatka-z-burakiem-i-orzechami (3), salatka-grecka (3) |
| coś z buraków | 1,00 | 1,00 | krem-z-burakow (3), salatka-z-burakiem-i-orzechami (3), hummus-z-warzywami (0) |
| owsianka | 1,00 | 0,98 | owsianka-z-bananem-i-kakao (3), owsianka-z-jablkiem (3), owsianka-z-jagodami (3) |
| krewetki | 1,00 | 1,00 | makaron-z-krewetkami (3), twarozek-z-rzodkiewka (0), klopsiki-w-sosie-pomidorowym (0) |
| szybki obiad z rybą | 0,50 | 0,34 | dorsz-pieczony-z-ziemniakami (1), kanapki-z-pasta-z-makreli (0), makaron-z-krewetkami (1) |
| wegańska zupa | 0,75 | 0,61 | zupa-ogorkowa (0), kapusniak (3), zupa-z-czerwonej-soczewicy (3) |
| makaron z warzywami, bezmięsny | 1,00 | 0,78 | lazanki-z-kapusta-i-pieczarkami (3), makaron-z-kurczakiem-i-brokulem (0), makaron-z-lososiem-i-szpinakiem (1) |
| kolacja z jajkami w 15 minut | 1,00 | 0,45 | jajka-na-miekko-z-rzodkiewka (0), kanapki-z-pasta-jajeczna (0), tosty-z-awokado-i-jajkiem (3) |
| zupa krem na kolację | 1,00 | 0,69 | zupa-ogorkowa (0), krem-z-burakow (3), zupa-pomidorowa-z-ryzem (2) |
| sałatka z fetą | 1,00 | 0,97 | salatka-z-pieczona-dynia (3), salatka-z-burakiem-i-orzechami (3), salatka-grecka (3) |
| ciepła kolacja wegetariańska do 30 minut | 0,18 | 0,06 | gulasz-wolowy (0), krem-z-burakow (0), jaglanka-kakaowa-z-bananem (0) |
| obiad z wołowiną dla czterech osób | 1,00 | 0,79 | chili-z-fasola (3), gulasz-wolowy (3), kurczak-z-ryzem-i-brokulem (0) |
| obiad bez mięsa i ryb | 0,18 | 0,00 | salatka-ziemniaczana-z-makrela (0), szakszuka (0), chili-z-fasola (0) |
| makaron bez śmietany | 1,00 | 0,72 | makaron-z-lososiem-i-szpinakiem (0), lazanki-z-kapusta-i-pieczarkami (3), makaron-z-kurczakiem-i-brokulem (0) |
| sałatka bez sera | 1,00 | 0,85 | salatka-ziemniaczana-z-makrela (3), salatka-grecka (0), salatka-z-burakiem-i-orzechami (0) |
| obiad z kurczakiem bez glutenu | 1,00 | 0,65 | kurczak-z-ryzem-i-brokulem (0), kurczak-pieczony-z-warzywami (3), makaron-z-kurczakiem-i-brokulem (0) |
| ryba na obiad bez glutenu | 0,33 | 0,23 | kanapki-z-pasta-z-makreli (0), salatka-ziemniaczana-z-makrela (0), dorsz-pieczony-z-ziemniakami (3) |
| coś lekkiego na kolację | 0,18 | 0,12 | jajka-na-miekko-z-rzodkiewka (0), twarozek-z-rzodkiewka (2), omlet-na-slodko-z-jablkiem (0) |
| tradycyjny polski obiad | 0,30 | 0,00 | szakszuka (0), omlet-ze-szpinakiem-i-feta (0), salatka-z-burakiem-i-orzechami (0) |
| coś dla dzieci | 0,40 | 0,37 | nalesniki-z-twarogiem (3), jajka-na-miekko-z-rzodkiewka (0), twarozek-z-rzodkiewka (0) |
| danie w stylu azjatyckim | 0,25 | 0,00 | salatka-z-pieczona-dynia (0), zupa-krem-z-dyni (0), dorsz-pieczony-z-ziemniakami (0) |
| śródziemnomorskie smaki | 0,60 | 0,25 | dorsz-pieczony-z-ziemniakami (0), salatka-ziemniaczana-z-makrela (0), makaron-z-krewetkami (3) |
| sushi | - | - | szakszuka (0), makaron-z-lososiem-i-szpinakiem (0), kuskus-z-warzywami-i-ciecierzyca (0) |
| sernik | - | - | dorsz-pieczony-z-ziemniakami (0), kurczak-pieczony-z-warzywami (0), salatka-grecka (0) |
| pierogi ruskie | - | - | dorsz-pieczony-z-ziemniakami (0), szakszuka (0), tortilla-z-kurczakiem (0) |
| wymiana opon w samochodzie | - | - | kotlet-schabowy (0), omlet-ze-szpinakiem-i-feta (0), makaron-z-cukinia-i-feta (0) |
