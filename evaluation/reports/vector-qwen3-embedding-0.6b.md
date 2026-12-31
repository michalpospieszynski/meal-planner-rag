# Wyszukiwanie wektorowe

Plik tworzy profil `evaluate`, nie edytuj go ręcznie. Opis miar: `docs/ewaluacja.md`.

- data: 2026-12-31, commit: ccce068
- filtr SQL: warunki z `queries.json`, odczytane z zapytań przez człowieka
- model embeddingów: `qwen3-embedding:0.6b`
- wektor przepisu obejmuje: tytuł i opis
- tekst przed zapytaniem: `Instruct: Given a request for a meal, retrieve recipes that match the request\nQuery:`
- czas całego zapytania: p50 23 ms, p95 26 ms

## Wyniki
| Zapytania | Liczba | Recall@20 | nDCG@10 | MRR@10 |
|---|---|---|---|---|
| część `test` (do raportu) | 18 | 0,835 | 0,744 | 0,786 |
| część `dev` (do ulepszania) | 26 | 0,856 | 0,700 | 0,761 |
| wszystkie: proste | 14 | 0,948 | 0,950 | 1,000 |
| wszystkie: z kilkoma warunkami | 14 | 0,946 | 0,738 | 0,762 |
| wszystkie: z negacją | 8 | 0,901 | 0,774 | 0,775 |
| wszystkie: nieprecyzyjne | 8 | 0,447 | 0,218 | 0,384 |

## Punkty najlepszego wyniku
Pokazują, czy po samych punktach da się poznać, że nie mamy pasującego przepisu. 0 oznacza brak wyników.
Skala zależy od sposobu wyszukiwania, więc nie porównuj jej między raportami.

| Zapytania z `dev` | Najniższe | Mediana | Najwyższe |
|---|---|---|---|
| z pasującym przepisem | 0,461 | 0,555 | 0,758 |
| bez pasującego przepisu | 0,390 | 0,426 | 0,504 |

## Zapytania z części `dev`
Szczegółów części `test` celowo nie ma, żeby niczego pod nią nie stroić.

| Zapytanie | Recall@20 | nDCG@10 | Pierwsze trzy wyniki (ocena) |
|---|---|---|---|
| zupa pomidorowa | 1,00 | 0,96 | zupa-pomidorowa-z-ryzem (3), spaghetti-z-soczewica (0), tofucznica-z-pomidorem (0) |
| naleśniki | 1,00 | 0,96 | nalesniki-z-twarogiem (3), salatka-ziemniaczana-z-makrela (0), spaghetti-bolonskie (0) |
| kurczak | 1,00 | 1,00 | kurczak-z-ryzem-i-brokulem (3), kurczak-pieczony-z-warzywami (3), kurczak-w-mleku-kokosowym (3) |
| danie z łososiem | 1,00 | 0,92 | losos-pieczony-z-ryzem (3), makaron-z-lososiem-i-szpinakiem (3), gulasz-wolowy (0) |
| sałatka | 0,83 | 0,92 | salatka-grecka (3), salatka-ziemniaczana-z-makrela (3), salatka-z-tunczykiem-i-fasola (3) |
| coś z buraków | 1,00 | 1,00 | krem-z-burakow (3), salatka-z-burakiem-i-orzechami (3), kurczak-z-ryzem-i-brokulem (0) |
| owsianka | 1,00 | 0,85 | owsianka-z-jablkiem (3), owsianka-z-jagodami (3), gulasz-wolowy (0) |
| krewetki | 1,00 | 1,00 | makaron-z-krewetkami (3), zupa-krem-z-brokulow (0), krupnik (0) |
| szybki obiad z rybą | 0,50 | 0,24 | dorsz-pieczony-z-ziemniakami (1), zupa-pomidorowa-z-ryzem (0), dorsz-w-pomidorach (3) |
| wegańska zupa | 0,75 | 0,61 | zupa-ogorkowa (0), zupa-pomidorowa-z-ryzem (3), zupa-z-czerwonej-soczewicy (3) |
| makaron z warzywami, bezmięsny | 1,00 | 0,61 | makaron-z-lososiem-i-szpinakiem (1), makaron-z-krewetkami (1), makaron-z-cukinia-i-feta (3) |
| kolacja z jajkami w 15 minut | 1,00 | 1,00 | jajecznica-z-pieczarkami (3), tosty-z-awokado-i-jajkiem (3), jajecznica-ze-szczypiorkiem (3) |
| zupa krem na kolację | 1,00 | 0,79 | zupa-krem-z-brokulow (3), krem-z-burakow (3), zupa-z-czerwonej-soczewicy (1) |
| sałatka z fetą | 1,00 | 0,97 | salatka-grecka (3), salatka-z-burakiem-i-orzechami (3), salatka-z-pieczona-dynia (3) |
| ciepła kolacja wegetariańska do 30 minut | 1,00 | 0,48 | kanapki-z-pasta-jajeczna (0), zupa-krem-z-brokulow (3), tosty-z-awokado-i-jajkiem (2) |
| obiad z wołowiną dla czterech osób | 1,00 | 0,91 | chili-z-fasola (3), gulasz-wolowy (3), dorsz-w-pomidorach (0) |
| obiad bez mięsa i ryb | 0,71 | 0,54 | chili-z-fasola (0), zupa-pomidorowa-z-ryzem (3), curry-z-ciecierzyca (3) |
| makaron bez śmietany | 1,00 | 0,96 | makaron-z-krewetkami (3), makaron-z-cukinia-i-feta (3), lazanki-z-kapusta-i-pieczarkami (3) |
| sałatka bez sera | 1,00 | 1,00 | salatka-ziemniaczana-z-makrela (3), salatka-z-tunczykiem-i-fasola (3), owsianka-z-jablkiem (0) |
| obiad z kurczakiem bez glutenu | 1,00 | 0,92 | kurczak-w-mleku-kokosowym (3), gulasz-wolowy (0), kurczak-pieczony-z-warzywami (3) |
| ryba na obiad bez glutenu | 1,00 | 0,50 | gulasz-wolowy (0), dorsz-pieczony-z-ziemniakami (3), krem-z-burakow (0) |
| coś lekkiego na kolację | 0,27 | 0,00 | placki-z-cukinii (0), curry-z-ciecierzyca (0), jajecznica-ze-szczypiorkiem (0) |
| tradycyjny polski obiad | 0,70 | 0,45 | spaghetti-bolonskie (0), gulasz-wolowy (2), zupa-pomidorowa-z-ryzem (3) |
| coś dla dzieci | 0,50 | 0,28 | klopsiki-w-sosie-pomidorowym (3), jogurt-z-jablkiem-i-orzechami (0), salatka-z-tunczykiem-i-fasola (0) |
| danie w stylu azjatyckim | 0,50 | 0,12 | tosty-z-awokado-i-jajkiem (0), kanapki-z-pasta-jajeczna (0), szakszuka (0) |
| śródziemnomorskie smaki | 0,50 | 0,19 | salatka-ziemniaczana-z-makrela (0), spaghetti-z-soczewica (2), klopsiki-w-sosie-pomidorowym (0) |
| sushi | - | - | tofucznica-z-pomidorem (0), dorsz-w-pomidorach (0), tofu-z-warzywami-i-ryzem (0) |
| sernik | - | - | curry-z-ciecierzyca (0), spaghetti-bolonskie (0), szakszuka (0) |
| pierogi ruskie | - | - | zupa-pomidorowa-z-ryzem (0), gulasz-wolowy (0), spaghetti-bolonskie (0) |
| wymiana opon w samochodzie | - | - | kanapki-z-pasta-z-fasoli (0), owsianka-z-jagodami (0), salatka-ziemniaczana-z-makrela (0) |
