# Wyszukiwanie hybrydowe (RRF) i reranking

Plik tworzy profil `evaluate`, nie edytuj go ręcznie. Opis miar: `docs/ewaluacja.md`.

- data: 2026-12-31, commit: 35897f2
- filtr SQL: warunki z `queries.json`, odczytane z zapytań przez człowieka
- słowa szukane w: tytule, składnikach i opisie, w tej kolejności ważności
- model embeddingów: `bge-m3`
- wektor przepisu obejmuje: tytuł i opis
- tekst przed zapytaniem: brak
- reranker: `polish-reranker-roberta-v3` (cross-encoder)
- czas całego zapytania: p50 3646 ms, p95 3964 ms

## Wyniki
| Zapytania | Liczba | Recall@20 | nDCG@10 | MRR@10 |
|---|---|---|---|---|
| część `test` (do raportu) | 18 | 0,864 | 0,818 | 0,906 |
| część `dev` (do ulepszania) | 26 | 0,888 | 0,828 | 0,917 |
| wszystkie: proste | 14 | 0,974 | 0,949 | 1,000 |
| wszystkie: z kilkoma warunkami | 14 | 0,982 | 0,930 | 0,964 |
| wszystkie: z negacją | 8 | 1,000 | 0,894 | 0,854 |
| wszystkie: nieprecyzyjne | 8 | 0,407 | 0,348 | 0,726 |

## Punkty najlepszego wyniku
Pokazują, czy po samych punktach da się poznać, że nie mamy pasującego przepisu. 0 oznacza brak wyników.
Skala zależy od sposobu wyszukiwania, więc nie porównuj jej między raportami.

| Zapytania z `dev` | Najniższe | Mediana | Najwyższe |
|---|---|---|---|
| z pasującym przepisem | 2,591 | 6,313 | 9,225 |
| bez pasującego przepisu | -1,856 | 3,550 | 4,817 |

## Zapytania z części `dev`
Szczegółów części `test` celowo nie ma, żeby niczego pod nią nie stroić.

| Zapytanie | Recall@20 | nDCG@10 | Pierwsze trzy wyniki (ocena) |
|---|---|---|---|
| zupa pomidorowa | 1,00 | 0,98 | zupa-pomidorowa-z-ryzem (3), szakszuka (0), zupa-z-czerwonej-soczewicy (1) |
| naleśniki | 1,00 | 1,00 | nalesniki-z-twarogiem (3), placuszki-bananowe (1), placki-z-cukinii (0) |
| kurczak | 1,00 | 0,97 | kurczak-w-mleku-kokosowym (3), kurczak-pieczony-z-warzywami (3), kurczak-z-ryzem-i-brokulem (3) |
| danie z łososiem | 1,00 | 1,00 | losos-pieczony-z-ryzem (3), makaron-z-lososiem-i-szpinakiem (3), dorsz-pieczony-z-ziemniakami (1) |
| sałatka | 0,83 | 0,95 | salatka-grecka (3), salatka-z-burakiem-i-orzechami (3), salatka-z-tunczykiem-i-fasola (3) |
| coś z buraków | 1,00 | 1,00 | krem-z-burakow (3), salatka-z-burakiem-i-orzechami (3), zupa-krem-z-brokulow (0) |
| owsianka | 1,00 | 0,98 | owsianka-z-jablkiem (3), owsianka-z-jagodami (3), owsianka-z-bananem-i-kakao (3) |
| krewetki | 1,00 | 1,00 | makaron-z-krewetkami (3), szakszuka (0), kanapki-z-pasta-z-makreli (0) |
| szybki obiad z rybą | 0,75 | 0,82 | makaron-z-lososiem-i-szpinakiem (3), losos-pieczony-z-ryzem (3), dorsz-pieczony-z-ziemniakami (1) |
| wegańska zupa | 1,00 | 0,83 | zupa-z-czerwonej-soczewicy (3), curry-z-ciecierzyca (0), zupa-krem-z-dyni (3) |
| makaron z warzywami, bezmięsny | 1,00 | 0,96 | lazanki-z-kapusta-i-pieczarkami (3), makaron-z-cukinia-i-feta (3), kuskus-z-warzywami-i-ciecierzyca (0) |
| kolacja z jajkami w 15 minut | 1,00 | 1,00 | jajecznica-z-pieczarkami (3), tosty-z-awokado-i-jajkiem (3), omlet-ze-szpinakiem-i-feta (3) |
| zupa krem na kolację | 1,00 | 0,99 | krem-z-burakow (3), zupa-krem-z-brokulow (3), zupa-krem-z-dyni (3) |
| sałatka z fetą | 1,00 | 0,97 | salatka-z-burakiem-i-orzechami (3), salatka-z-pieczona-dynia (3), salatka-grecka (3) |
| ciepła kolacja wegetariańska do 30 minut | 1,00 | 0,82 | tofu-z-warzywami-i-ryzem (3), zupa-krem-z-brokulow (3), placki-z-cukinii (3) |
| obiad z wołowiną dla czterech osób | 1,00 | 0,76 | kotlet-schabowy (0), chili-z-fasola (3), gulasz-wolowy (3) |
| obiad bez mięsa i ryb | 1,00 | 1,00 | tofu-z-warzywami-i-ryzem (3), zupa-krem-z-brokulow (3), krem-z-burakow (3) |
| makaron bez śmietany | 1,00 | 0,50 | peczotto-z-pieczarkami (0), nalesniki-z-twarogiem (0), lazanki-z-kapusta-i-pieczarkami (3) |
| sałatka bez sera | 1,00 | 0,65 | szakszuka (0), salatka-ziemniaczana-z-makrela (3), kuskus-z-warzywami-i-ciecierzyca (0) |
| obiad z kurczakiem bez glutenu | 1,00 | 1,00 | kurczak-w-mleku-kokosowym (3), kurczak-pieczony-z-warzywami (3), curry-z-ciecierzyca (0) |
| ryba na obiad bez glutenu | 1,00 | 1,00 | losos-pieczony-z-ryzem (3), dorsz-pieczony-z-ziemniakami (3), salatka-z-tunczykiem-i-fasola (3) |
| coś lekkiego na kolację | 0,45 | 0,40 | salatka-z-mozzarella-i-oliwkami (2), salatka-grecka (3), curry-z-ciecierzyca (0) |
| tradycyjny polski obiad | 0,80 | 0,80 | kotlet-schabowy (3), lazanki-z-kapusta-i-pieczarkami (3), zupa-ogorkowa (3) |
| coś dla dzieci | 0,40 | 0,46 | placuszki-bananowe (3), owsianka-z-jagodami (0), owsianka-z-bananem-i-kakao (2) |
| danie w stylu azjatyckim | 0,25 | 0,25 | szakszuka (0), curry-z-ciecierzyca (3), kuskus-z-warzywami-i-ciecierzyca (0) |
| śródziemnomorskie smaki | 0,60 | 0,42 | makaron-z-krewetkami (3), kanapki-z-pasta-z-makreli (0), salatka-z-tunczykiem-i-fasola (0) |
| sushi | - | - | makaron-z-lososiem-i-szpinakiem (0), losos-pieczony-z-ryzem (0), dorsz-w-pomidorach (0) |
| sernik | - | - | twarozek-z-rzodkiewka (0), szakszuka (0), krem-z-burakow (0) |
| pierogi ruskie | - | - | szakszuka (0), nalesniki-z-twarogiem (0), peczotto-z-pieczarkami (0) |
| wymiana opon w samochodzie | - | - | zupa-ogorkowa (0), zupa-krem-z-dyni (0), kanapki-z-pasta-z-makreli (0) |
