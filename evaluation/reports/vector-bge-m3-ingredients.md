# Wyszukiwanie wektorowe

Plik tworzy profil `evaluate`, nie edytuj go ręcznie. Opis miar: `docs/ewaluacja.md`.

- data: 2026-12-31, commit: fefc8e7
- filtr SQL: warunki z `queries.json`, odczytane z zapytań przez człowieka
- model embeddingów: `bge-m3`
- wektor przepisu obejmuje: tytuł, składniki i opis
- tekst przed zapytaniem: brak
- czas całego zapytania: p50 23 ms, p95 25 ms

## Wyniki
| Zapytania | Liczba | Recall@20 | nDCG@10 | MRR@10 |
|---|---|---|---|---|
| część `test` (do raportu) | 18 | 0,877 | 0,807 | 0,845 |
| część `dev` (do ulepszania) | 26 | 0,888 | 0,779 | 0,873 |
| wszystkie: proste | 14 | 0,986 | 0,975 | 1,000 |
| wszystkie: z kilkoma warunkami | 14 | 0,982 | 0,870 | 0,875 |
| wszystkie: z negacją | 8 | 1,000 | 0,933 | 1,000 |
| wszystkie: nieprecyzyjne | 8 | 0,414 | 0,185 | 0,457 |

## Punkty najlepszego wyniku
Pokazują, czy po samych punktach da się poznać, że nie mamy pasującego przepisu. 0 oznacza brak wyników.
Skala zależy od sposobu wyszukiwania, więc nie porównuj jej między raportami.

| Zapytania z `dev` | Najniższe | Mediana | Najwyższe |
|---|---|---|---|
| z pasującym przepisem | 0,444 | 0,542 | 0,704 |
| bez pasującego przepisu | 0,345 | 0,433 | 0,474 |

## Zapytania z części `dev`
Szczegółów części `test` celowo nie ma, żeby niczego pod nią nie stroić.

| Zapytanie | Recall@20 | nDCG@10 | Pierwsze trzy wyniki (ocena) |
|---|---|---|---|
| zupa pomidorowa | 1,00 | 1,00 | zupa-pomidorowa-z-ryzem (3), zupa-z-czerwonej-soczewicy (1), szakszuka (0) |
| naleśniki | 1,00 | 1,00 | nalesniki-z-twarogiem (3), placuszki-bananowe (1), owsianka-z-bananem-i-kakao (0) |
| kurczak | 1,00 | 1,00 | kurczak-pieczony-z-warzywami (3), tortilla-z-kurczakiem (3), kurczak-z-ryzem-i-brokulem (3) |
| danie z łososiem | 1,00 | 1,00 | makaron-z-lososiem-i-szpinakiem (3), losos-pieczony-z-ryzem (3), dorsz-w-pomidorach (1) |
| sałatka | 1,00 | 0,95 | salatka-grecka (3), salatka-z-tunczykiem-i-fasola (3), salatka-z-pieczona-dynia (3) |
| coś z buraków | 1,00 | 1,00 | krem-z-burakow (3), salatka-z-burakiem-i-orzechami (3), hummus-z-warzywami (0) |
| owsianka | 1,00 | 0,98 | owsianka-z-jablkiem (3), owsianka-z-bananem-i-kakao (3), owsianka-z-jagodami (3) |
| krewetki | 1,00 | 1,00 | makaron-z-krewetkami (3), klopsiki-w-sosie-pomidorowym (0), spaghetti-z-soczewica (0) |
| szybki obiad z rybą | 0,75 | 0,51 | dorsz-pieczony-z-ziemniakami (1), makaron-z-krewetkami (1), kurczak-z-ryzem-i-brokulem (0) |
| wegańska zupa | 1,00 | 0,83 | kapusniak (3), zupa-z-czerwonej-soczewicy (3), zupa-pomidorowa-z-ryzem (3) |
| makaron z warzywami, bezmięsny | 1,00 | 0,88 | lazanki-z-kapusta-i-pieczarkami (3), makaron-z-lososiem-i-szpinakiem (1), makaron-z-krewetkami (1) |
| kolacja z jajkami w 15 minut | 1,00 | 1,00 | tosty-z-awokado-i-jajkiem (3), jajecznica-z-pieczarkami (3), jajecznica-ze-szczypiorkiem (3) |
| zupa krem na kolację | 1,00 | 0,72 | zupa-z-czerwonej-soczewicy (1), zupa-pomidorowa-z-ryzem (2), krem-z-burakow (3) |
| sałatka z fetą | 1,00 | 0,97 | salatka-z-pieczona-dynia (3), salatka-z-burakiem-i-orzechami (3), salatka-grecka (3) |
| ciepła kolacja wegetariańska do 30 minut | 1,00 | 0,67 | tosty-z-awokado-i-jajkiem (2), kanapki-z-pasta-jajeczna (0), szakszuka (3) |
| obiad z wołowiną dla czterech osób | 1,00 | 0,96 | chili-z-fasola (3), gulasz-wolowy (3), kurczak-z-ryzem-i-brokulem (0) |
| obiad bez mięsa i ryb | 1,00 | 1,00 | tofu-z-warzywami-i-ryzem (3), kuskus-z-warzywami-i-ciecierzyca (3), spaghetti-z-soczewica (3) |
| makaron bez śmietany | 1,00 | 1,00 | lazanki-z-kapusta-i-pieczarkami (3), makaron-z-cukinia-i-feta (3), spaghetti-bolonskie (3) |
| sałatka bez sera | 1,00 | 1,00 | salatka-ziemniaczana-z-makrela (3), salatka-z-tunczykiem-i-fasola (3), kotlet-schabowy (0) |
| obiad z kurczakiem bez glutenu | 1,00 | 1,00 | kurczak-pieczony-z-warzywami (3), kurczak-w-mleku-kokosowym (3), gulasz-wolowy (0) |
| ryba na obiad bez glutenu | 1,00 | 0,65 | dorsz-pieczony-z-ziemniakami (3), gulasz-wolowy (0), chili-z-fasola (0) |
| coś lekkiego na kolację | 0,18 | 0,10 | nalesniki-z-twarogiem (0), szakszuka (0), salatka-z-mozzarella-i-oliwkami (2) |
| tradycyjny polski obiad | 0,90 | 0,20 | losos-pieczony-z-ryzem (0), dorsz-pieczony-z-ziemniakami (2), kurczak-pieczony-z-warzywami (0) |
| coś dla dzieci | 0,40 | 0,37 | nalesniki-z-twarogiem (3), jajka-na-miekko-z-rzodkiewka (0), jaglanka-z-jablkiem-i-rodzynkami (0) |
| danie w stylu azjatyckim | 0,25 | 0,12 | salatka-z-pieczona-dynia (0), zupa-krem-z-dyni (0), dorsz-pieczony-z-ziemniakami (0) |
| śródziemnomorskie smaki | 0,60 | 0,34 | makaron-z-krewetkami (3), salatka-ziemniaczana-z-makrela (0), dorsz-pieczony-z-ziemniakami (0) |
| sushi | - | - | tofu-z-warzywami-i-ryzem (0), szakszuka (0), curry-z-ciecierzyca (0) |
| sernik | - | - | kurczak-pieczony-z-warzywami (0), dorsz-pieczony-z-ziemniakami (0), krupnik (0) |
| pierogi ruskie | - | - | dorsz-pieczony-z-ziemniakami (0), kurczak-z-ryzem-i-brokulem (0), kurczak-pieczony-z-warzywami (0) |
| wymiana opon w samochodzie | - | - | omlet-ze-szpinakiem-i-feta (0), kanapki-z-pasta-z-fasoli (0), makaron-z-cukinia-i-feta (0) |
