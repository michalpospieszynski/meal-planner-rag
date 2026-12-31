# Wyszukiwanie wektorowe

Plik tworzy profil `evaluate`, nie edytuj go ręcznie. Opis miar: `docs/ewaluacja.md`.

- data: 2026-12-31, commit: a3aa2a4
- model embeddingów: `bge-m3`
- wektor przepisu obejmuje: tytuł, składniki i opis
- tekst przed zapytaniem: brak
- czas całego zapytania: p50 27 ms, p95 28 ms

## Wyniki
| Zapytania | Liczba | Recall@20 | nDCG@10 | MRR@10 |
|---|---|---|---|---|
| część `test` (do raportu) | 18 | 0,861 | 0,645 | 0,654 |
| część `dev` (do ulepszania) | 26 | 0,779 | 0,618 | 0,654 |
| wszystkie: proste | 14 | 0,986 | 0,975 | 1,000 |
| wszystkie: z kilkoma warunkami | 14 | 0,906 | 0,682 | 0,657 |
| wszystkie: z negacją | 8 | 0,820 | 0,392 | 0,309 |
| wszystkie: nieprecyzyjne | 8 | 0,339 | 0,167 | 0,389 |

## Punkty najlepszego wyniku
Pokazują, czy po samych punktach da się poznać, że nie mamy pasującego przepisu. 0 oznacza brak wyników.
Skala zależy od sposobu wyszukiwania, więc nie porównuj jej między raportami.

| Zapytania z `dev` | Najniższe | Mediana | Najwyższe |
|---|---|---|---|
| z pasującym przepisem | 0,455 | 0,563 | 0,704 |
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
| szybki obiad z rybą | 0,75 | 0,35 | dorsz-pieczony-z-ziemniakami (1), makaron-z-krewetkami (1), kanapki-z-pasta-z-makreli (0) |
| wegańska zupa | 0,75 | 0,61 | zupa-ogorkowa (0), kapusniak (3), zupa-z-czerwonej-soczewicy (3) |
| makaron z warzywami, bezmięsny | 1,00 | 0,81 | lazanki-z-kapusta-i-pieczarkami (3), makaron-z-kurczakiem-i-brokulem (0), makaron-z-lososiem-i-szpinakiem (1) |
| kolacja z jajkami w 15 minut | 1,00 | 0,47 | jajka-na-miekko-z-rzodkiewka (0), kanapki-z-pasta-jajeczna (0), tosty-z-awokado-i-jajkiem (3) |
| zupa krem na kolację | 1,00 | 0,69 | zupa-z-czerwonej-soczewicy (1), zupa-pomidorowa-z-ryzem (2), krem-z-burakow (3) |
| sałatka z fetą | 1,00 | 0,97 | salatka-z-pieczona-dynia (3), salatka-z-burakiem-i-orzechami (3), salatka-grecka (3) |
| ciepła kolacja wegetariańska do 30 minut | 0,18 | 0,04 | gulasz-wolowy (0), jajka-na-miekko-z-rzodkiewka (0), kurczak-pieczony-z-warzywami (0) |
| obiad z wołowiną dla czterech osób | 1,00 | 0,96 | chili-z-fasola (3), gulasz-wolowy (3), kurczak-z-ryzem-i-brokulem (0) |
| obiad bez mięsa i ryb | 0,18 | 0,06 | kurczak-z-ryzem-i-brokulem (0), szakszuka (0), makaron-z-kurczakiem-i-brokulem (0) |
| makaron bez śmietany | 1,00 | 0,73 | makaron-z-lososiem-i-szpinakiem (0), lazanki-z-kapusta-i-pieczarkami (3), makaron-z-kurczakiem-i-brokulem (0) |
| sałatka bez sera | 1,00 | 0,62 | salatka-grecka (0), salatka-ziemniaczana-z-makrela (3), salatka-z-burakiem-i-orzechami (0) |
| obiad z kurczakiem bez glutenu | 1,00 | 0,65 | kurczak-z-ryzem-i-brokulem (0), kurczak-pieczony-z-warzywami (3), makaron-z-kurczakiem-i-brokulem (0) |
| ryba na obiad bez glutenu | 0,67 | 0,20 | kanapki-z-pasta-z-makreli (0), makaron-z-krewetkami (0), salatka-ziemniaczana-z-makrela (0) |
| coś lekkiego na kolację | 0,18 | 0,04 | jajka-na-miekko-z-rzodkiewka (0), omlet-na-slodko-z-jablkiem (0), nalesniki-z-twarogiem (0) |
| tradycyjny polski obiad | 0,30 | 0,11 | szakszuka (0), jajka-na-miekko-z-rzodkiewka (0), salatka-z-burakiem-i-orzechami (0) |
| coś dla dzieci | 0,40 | 0,37 | nalesniki-z-twarogiem (3), jajka-na-miekko-z-rzodkiewka (0), jaglanka-z-jablkiem-i-rodzynkami (0) |
| danie w stylu azjatyckim | 0,25 | 0,12 | salatka-z-pieczona-dynia (0), zupa-krem-z-dyni (0), dorsz-pieczony-z-ziemniakami (0) |
| śródziemnomorskie smaki | 0,60 | 0,34 | makaron-z-krewetkami (3), salatka-ziemniaczana-z-makrela (0), dorsz-pieczony-z-ziemniakami (0) |
| sushi | - | - | tofu-z-warzywami-i-ryzem (0), szakszuka (0), curry-z-ciecierzyca (0) |
| sernik | - | - | kurczak-pieczony-z-warzywami (0), dorsz-pieczony-z-ziemniakami (0), krupnik (0) |
| pierogi ruskie | - | - | dorsz-pieczony-z-ziemniakami (0), kurczak-z-ryzem-i-brokulem (0), kurczak-pieczony-z-warzywami (0) |
| wymiana opon w samochodzie | - | - | omlet-ze-szpinakiem-i-feta (0), kanapki-z-pasta-z-fasoli (0), makaron-z-cukinia-i-feta (0) |
