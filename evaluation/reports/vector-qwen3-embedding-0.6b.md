# Wyszukiwanie wektorowe

Plik tworzy profil `evaluate`, nie edytuj go ręcznie. Opis miar: `docs/ewaluacja.md`.

- data: 2026-12-31, commit: a3aa2a4
- model embeddingów: `qwen3-embedding:0.6b`
- wektor przepisu obejmuje: tytuł i opis
- tekst przed zapytaniem: `Instruct: Given a request for a meal, retrieve recipes that match the request\nQuery:`
- czas całego zapytania: p50 26 ms, p95 45 ms

## Wyniki
| Zapytania | Liczba | Recall@20 | nDCG@10 | MRR@10 |
|---|---|---|---|---|
| część `test` (do raportu) | 18 | 0,777 | 0,632 | 0,681 |
| część `dev` (do ulepszania) | 26 | 0,777 | 0,607 | 0,646 |
| wszystkie: proste | 14 | 0,948 | 0,950 | 1,000 |
| wszystkie: z kilkoma warunkami | 14 | 0,840 | 0,636 | 0,667 |
| wszystkie: z negacją | 8 | 0,733 | 0,427 | 0,351 |
| wszystkie: nieprecyzyjne | 8 | 0,412 | 0,192 | 0,363 |

## Punkty najlepszego wyniku
Pokazują, czy po samych punktach da się poznać, że nie mamy pasującego przepisu. 0 oznacza brak wyników.
Skala zależy od sposobu wyszukiwania, więc nie porównuj jej między raportami.

| Zapytania z `dev` | Najniższe | Mediana | Najwyższe |
|---|---|---|---|
| z pasującym przepisem | 0,461 | 0,586 | 0,758 |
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
| kolacja z jajkami w 15 minut | 0,75 | 0,51 | jajka-na-miekko-z-rzodkiewka (0), kanapki-z-pasta-jajeczna (0), jajecznica-z-pieczarkami (3) |
| zupa krem na kolację | 1,00 | 0,77 | zupa-krem-z-brokulow (3), krem-z-burakow (3), zupa-ogorkowa (0) |
| sałatka z fetą | 1,00 | 0,97 | salatka-grecka (3), salatka-z-burakiem-i-orzechami (3), salatka-z-pieczona-dynia (3) |
| ciepła kolacja wegetariańska do 30 minut | 0,09 | 0,00 | zupa-z-czerwonej-soczewicy (0), zupa-ogorkowa (0), kurczak-pieczony-z-warzywami (0) |
| obiad z wołowiną dla czterech osób | 1,00 | 0,87 | chili-z-fasola (3), gulasz-wolowy (3), twarozek-z-rzodkiewka (0) |
| obiad bez mięsa i ryb | 0,41 | 0,32 | chili-z-fasola (0), zupa-pomidorowa-z-ryzem (3), curry-z-ciecierzyca (3) |
| makaron bez śmietany | 1,00 | 0,72 | makaron-z-lososiem-i-szpinakiem (0), makaron-z-krewetkami (3), makaron-z-cukinia-i-feta (3) |
| sałatka bez sera | 1,00 | 0,69 | salatka-grecka (0), salatka-ziemniaczana-z-makrela (3), salatka-z-tunczykiem-i-fasola (3) |
| obiad z kurczakiem bez glutenu | 1,00 | 0,54 | tortilla-z-kurczakiem (0), kurczak-z-ryzem-i-brokulem (0), kurczak-w-mleku-kokosowym (3) |
| ryba na obiad bez glutenu | 0,67 | 0,44 | gulasz-wolowy (0), dorsz-pieczony-z-ziemniakami (3), kurczak-z-ryzem-i-brokulem (0) |
| coś lekkiego na kolację | 0,09 | 0,00 | klopsiki-w-sosie-pomidorowym (0), owsianka-z-jablkiem (0), placki-z-cukinii (0) |
| tradycyjny polski obiad | 0,60 | 0,24 | twarozek-z-rzodkiewka (0), spaghetti-bolonskie (0), gulasz-wolowy (2) |
| coś dla dzieci | 0,50 | 0,28 | klopsiki-w-sosie-pomidorowym (3), jogurt-z-jablkiem-i-orzechami (0), salatka-z-tunczykiem-i-fasola (0) |
| danie w stylu azjatyckim | 0,50 | 0,12 | tosty-z-awokado-i-jajkiem (0), kanapki-z-pasta-jajeczna (0), szakszuka (0) |
| śródziemnomorskie smaki | 0,50 | 0,19 | salatka-ziemniaczana-z-makrela (0), spaghetti-z-soczewica (2), klopsiki-w-sosie-pomidorowym (0) |
| sushi | - | - | tofucznica-z-pomidorem (0), dorsz-w-pomidorach (0), tofu-z-warzywami-i-ryzem (0) |
| sernik | - | - | curry-z-ciecierzyca (0), spaghetti-bolonskie (0), szakszuka (0) |
| pierogi ruskie | - | - | zupa-pomidorowa-z-ryzem (0), gulasz-wolowy (0), spaghetti-bolonskie (0) |
| wymiana opon w samochodzie | - | - | kanapki-z-pasta-z-fasoli (0), owsianka-z-jagodami (0), salatka-ziemniaczana-z-makrela (0) |
