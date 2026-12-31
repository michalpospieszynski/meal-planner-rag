# Wyszukiwanie wektorowe

Plik tworzy profil `evaluate`, nie edytuj go ręcznie. Opis miar: `docs/ewaluacja.md`.

- data: 2026-12-31, commit: ccce068
- filtr SQL: warunki z `queries.json`, odczytane z zapytań przez człowieka
- model embeddingów: `qwen3-embedding:0.6b`
- wektor przepisu obejmuje: tytuł, składniki i opis
- tekst przed zapytaniem: `Instruct: Given a request for a meal, retrieve recipes that match the request\nQuery:`
- czas całego zapytania: p50 24 ms, p95 26 ms

## Wyniki
| Zapytania | Liczba | Recall@20 | nDCG@10 | MRR@10 |
|---|---|---|---|---|
| część `test` (do raportu) | 18 | 0,839 | 0,764 | 0,826 |
| część `dev` (do ulepszania) | 26 | 0,849 | 0,716 | 0,772 |
| wszystkie: proste | 14 | 0,948 | 0,959 | 1,000 |
| wszystkie: z kilkoma warunkami | 14 | 0,940 | 0,757 | 0,768 |
| wszystkie: z negacją | 8 | 0,901 | 0,854 | 0,938 |
| wszystkie: nieprecyzyjne | 8 | 0,442 | 0,188 | 0,338 |

## Punkty najlepszego wyniku
Pokazują, czy po samych punktach da się poznać, że nie mamy pasującego przepisu. 0 oznacza brak wyników.
Skala zależy od sposobu wyszukiwania, więc nie porównuj jej między raportami.

| Zapytania z `dev` | Najniższe | Mediana | Najwyższe |
|---|---|---|---|
| z pasującym przepisem | 0,460 | 0,580 | 0,757 |
| bez pasującego przepisu | 0,403 | 0,413 | 0,495 |

## Zapytania z części `dev`
Szczegółów części `test` celowo nie ma, żeby niczego pod nią nie stroić.

| Zapytanie | Recall@20 | nDCG@10 | Pierwsze trzy wyniki (ocena) |
|---|---|---|---|
| zupa pomidorowa | 1,00 | 0,96 | zupa-pomidorowa-z-ryzem (3), spaghetti-z-soczewica (0), tofucznica-z-pomidorem (0) |
| naleśniki | 1,00 | 0,92 | nalesniki-z-twarogiem (3), salatka-ziemniaczana-z-makrela (0), spaghetti-bolonskie (0) |
| kurczak | 1,00 | 1,00 | kurczak-w-mleku-kokosowym (3), kurczak-pieczony-z-warzywami (3), kurczak-z-ryzem-i-brokulem (3) |
| danie z łososiem | 1,00 | 0,98 | losos-pieczony-z-ryzem (3), makaron-z-lososiem-i-szpinakiem (3), gulasz-wolowy (0) |
| sałatka | 0,83 | 0,92 | salatka-grecka (3), salatka-ziemniaczana-z-makrela (3), salatka-z-tunczykiem-i-fasola (3) |
| coś z buraków | 1,00 | 1,00 | krem-z-burakow (3), salatka-z-burakiem-i-orzechami (3), kurczak-z-ryzem-i-brokulem (0) |
| owsianka | 1,00 | 0,95 | owsianka-z-jagodami (3), owsianka-z-jablkiem (3), owsianka-z-bananem-i-kakao (3) |
| krewetki | 1,00 | 1,00 | makaron-z-krewetkami (3), zupa-krem-z-brokulow (0), krem-z-burakow (0) |
| szybki obiad z rybą | 0,50 | 0,35 | dorsz-pieczony-z-ziemniakami (1), zupa-pomidorowa-z-ryzem (0), dorsz-w-pomidorach (3) |
| wegańska zupa | 0,75 | 0,61 | zupa-ogorkowa (0), zupa-pomidorowa-z-ryzem (3), zupa-z-czerwonej-soczewicy (3) |
| makaron z warzywami, bezmięsny | 1,00 | 0,60 | makaron-z-lososiem-i-szpinakiem (1), makaron-z-krewetkami (1), makaron-z-kurczakiem-i-brokulem (0) |
| kolacja z jajkami w 15 minut | 1,00 | 1,00 | jajecznica-z-pieczarkami (3), tosty-z-awokado-i-jajkiem (3), jajecznica-ze-szczypiorkiem (3) |
| zupa krem na kolację | 1,00 | 0,93 | krem-z-burakow (3), zupa-krem-z-brokulow (3), zupa-z-czerwonej-soczewicy (1) |
| sałatka z fetą | 1,00 | 0,94 | salatka-z-pieczona-dynia (3), salatka-z-burakiem-i-orzechami (3), omlet-ze-szpinakiem-i-feta (0) |
| ciepła kolacja wegetariańska do 30 minut | 0,91 | 0,48 | tosty-z-awokado-i-jajkiem (2), kuskus-z-warzywami-i-ciecierzyca (3), szakszuka (3) |
| obiad z wołowiną dla czterech osób | 1,00 | 0,92 | chili-z-fasola (3), gulasz-wolowy (3), dorsz-w-pomidorach (0) |
| obiad bez mięsa i ryb | 0,71 | 0,65 | zupa-pomidorowa-z-ryzem (3), chili-z-fasola (0), curry-z-ciecierzyca (3) |
| makaron bez śmietany | 1,00 | 0,96 | makaron-z-krewetkami (3), makaron-z-cukinia-i-feta (3), lazanki-z-kapusta-i-pieczarkami (3) |
| sałatka bez sera | 1,00 | 1,00 | salatka-ziemniaczana-z-makrela (3), salatka-z-tunczykiem-i-fasola (3), szakszuka (0) |
| obiad z kurczakiem bez glutenu | 1,00 | 0,92 | kurczak-w-mleku-kokosowym (3), gulasz-wolowy (0), kurczak-pieczony-z-warzywami (3) |
| ryba na obiad bez glutenu | 1,00 | 0,67 | gulasz-wolowy (0), dorsz-pieczony-z-ziemniakami (3), losos-pieczony-z-ryzem (3) |
| coś lekkiego na kolację | 0,27 | 0,00 | placki-z-cukinii (0), salatka-ziemniaczana-z-makrela (0), jajecznica-ze-szczypiorkiem (0) |
| tradycyjny polski obiad | 0,80 | 0,48 | spaghetti-bolonskie (0), zupa-pomidorowa-z-ryzem (3), krupnik (3) |
| coś dla dzieci | 0,30 | 0,22 | jogurt-z-jablkiem-i-orzechami (0), klopsiki-w-sosie-pomidorowym (3), salatka-ziemniaczana-z-makrela (0) |
| danie w stylu azjatyckim | 0,50 | 0,00 | tosty-z-awokado-i-jajkiem (0), szakszuka (0), kanapki-z-pasta-jajeczna (0) |
| śródziemnomorskie smaki | 0,50 | 0,15 | salatka-ziemniaczana-z-makrela (0), spaghetti-z-soczewica (2), zupa-pomidorowa-z-ryzem (0) |
| sushi | - | - | tofucznica-z-pomidorem (0), tofu-z-warzywami-i-ryzem (0), dorsz-w-pomidorach (0) |
| sernik | - | - | spaghetti-bolonskie (0), salatka-ziemniaczana-z-makrela (0), makaron-z-lososiem-i-szpinakiem (0) |
| pierogi ruskie | - | - | zupa-pomidorowa-z-ryzem (0), kuskus-z-warzywami-i-ciecierzyca (0), peczotto-z-pieczarkami (0) |
| wymiana opon w samochodzie | - | - | owsianka-z-jagodami (0), owsianka-z-jablkiem (0), zupa-ogorkowa (0) |
