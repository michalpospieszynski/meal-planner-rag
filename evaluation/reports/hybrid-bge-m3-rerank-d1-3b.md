# Wyszukiwanie hybrydowe (RRF) i reranking

Plik tworzy profil `evaluate`, nie edytuj go ręcznie. Opis miar: `docs/ewaluacja.md`.

- data: 2026-12-31, commit: 98ae24d
- filtr SQL: warunki z `queries.json`, odczytane z zapytań przez człowieka
- słowa szukane w: tytule, składnikach i opisie, w tej kolejności ważności
- model embeddingów: `bge-m3`
- wektor przepisu obejmuje: tytuł i opis
- tekst przed zapytaniem: brak
- reranker: model decyzyjny `d1:3b`
- czas całego zapytania: p50 1313 ms, p95 1362 ms

## Wyniki
| Zapytania | Liczba | Recall@20 | nDCG@10 | MRR@10 |
|---|---|---|---|---|
| część `test` (do raportu) | 18 | 0,864 | 0,856 | 0,944 |
| część `dev` (do ulepszania) | 26 | 0,888 | 0,832 | 0,926 |
| wszystkie: proste | 14 | 0,974 | 0,973 | 1,000 |
| wszystkie: z kilkoma warunkami | 14 | 0,982 | 0,941 | 1,000 |
| wszystkie: z negacją | 8 | 1,000 | 0,906 | 0,875 |
| wszystkie: nieprecyzyjne | 8 | 0,407 | 0,374 | 0,760 |

## Punkty najlepszego wyniku
Pokazują, czy po samych punktach da się poznać, że nie mamy pasującego przepisu. 0 oznacza brak wyników.
Skala zależy od sposobu wyszukiwania, więc nie porównuj jej między raportami.

| Zapytania z `dev` | Najniższe | Mediana | Najwyższe |
|---|---|---|---|
| z pasującym przepisem | 0,895 | 2,393 | 2,786 |
| bez pasującego przepisu | 0,098 | 0,199 | 1,389 |

## Zapytania z części `dev`
Szczegółów części `test` celowo nie ma, żeby niczego pod nią nie stroić.

| Zapytanie | Recall@20 | nDCG@10 | Pierwsze trzy wyniki (ocena) |
|---|---|---|---|
| zupa pomidorowa | 1,00 | 0,96 | zupa-pomidorowa-z-ryzem (3), dorsz-w-pomidorach (0), klopsiki-w-sosie-pomidorowym (0) |
| naleśniki | 1,00 | 0,96 | nalesniki-z-twarogiem (3), krupnik (0), peczotto-z-pieczarkami (0) |
| kurczak | 1,00 | 1,00 | kurczak-pieczony-z-warzywami (3), kurczak-z-ryzem-i-brokulem (3), kurczak-w-mleku-kokosowym (3) |
| danie z łososiem | 1,00 | 1,00 | makaron-z-lososiem-i-szpinakiem (3), losos-pieczony-z-ryzem (3), dorsz-w-pomidorach (1) |
| sałatka | 0,83 | 0,95 | salatka-z-pieczona-dynia (3), salatka-z-tunczykiem-i-fasola (3), salatka-z-burakiem-i-orzechami (3) |
| coś z buraków | 1,00 | 1,00 | krem-z-burakow (3), salatka-z-burakiem-i-orzechami (3), salatka-ziemniaczana-z-makrela (0) |
| owsianka | 1,00 | 0,98 | owsianka-z-jagodami (3), owsianka-z-jablkiem (3), owsianka-z-bananem-i-kakao (3) |
| krewetki | 1,00 | 1,00 | makaron-z-krewetkami (3), zupa-krem-z-dyni (0), zupa-krem-z-brokulow (0) |
| szybki obiad z rybą | 0,75 | 0,78 | makaron-z-lososiem-i-szpinakiem (3), makaron-z-krewetkami (1), losos-pieczony-z-ryzem (3) |
| wegańska zupa | 1,00 | 1,00 | kapusniak (3), zupa-z-czerwonej-soczewicy (3), zupa-pomidorowa-z-ryzem (3) |
| makaron z warzywami, bezmięsny | 1,00 | 0,74 | lazanki-z-kapusta-i-pieczarkami (3), kapusniak (0), zupa-krem-z-brokulow (0) |
| kolacja z jajkami w 15 minut | 1,00 | 1,00 | jajecznica-z-pieczarkami (3), omlet-ze-szpinakiem-i-feta (3), jajecznica-ze-szczypiorkiem (3) |
| zupa krem na kolację | 1,00 | 0,98 | krem-z-burakow (3), zupa-krem-z-dyni (3), zupa-krem-z-brokulow (3) |
| sałatka z fetą | 1,00 | 0,97 | salatka-z-pieczona-dynia (3), salatka-z-burakiem-i-orzechami (3), salatka-grecka (3) |
| ciepła kolacja wegetariańska do 30 minut | 1,00 | 0,73 | tofu-z-warzywami-i-ryzem (3), kuskus-z-warzywami-i-ciecierzyca (3), tofucznica-z-pomidorem (3) |
| obiad z wołowiną dla czterech osób | 1,00 | 1,00 | gulasz-wolowy (3), chili-z-fasola (3), spaghetti-bolonskie (3) |
| obiad bez mięsa i ryb | 1,00 | 1,00 | spaghetti-z-soczewica (3), zupa-z-czerwonej-soczewicy (3), kapusniak (3) |
| makaron bez śmietany | 1,00 | 0,97 | spaghetti-bolonskie (3), makaron-z-krewetkami (3), lazanki-z-kapusta-i-pieczarkami (3) |
| sałatka bez sera | 1,00 | 1,00 | salatka-z-tunczykiem-i-fasola (3), salatka-ziemniaczana-z-makrela (3), tortilla-z-kurczakiem (0) |
| obiad z kurczakiem bez glutenu | 1,00 | 0,69 | curry-z-ciecierzyca (0), kurczak-w-mleku-kokosowym (3), kurczak-pieczony-z-warzywami (3) |
| ryba na obiad bez glutenu | 1,00 | 0,91 | losos-pieczony-z-ryzem (3), zupa-pomidorowa-z-ryzem (0), dorsz-pieczony-z-ziemniakami (3) |
| coś lekkiego na kolację | 0,45 | 0,20 | kanapki-z-pasta-jajeczna (0), placki-z-cukinii (0), twarozek-z-rzodkiewka (2) |
| tradycyjny polski obiad | 0,80 | 0,69 | kotlet-schabowy (3), schab-w-sosie-pieczarkowym (3), lazanki-z-kapusta-i-pieczarkami (3) |
| coś dla dzieci | 0,40 | 0,48 | placuszki-bananowe (3), omlet-na-slodko-z-jablkiem (2), owsianka-z-jagodami (0) |
| danie w stylu azjatyckim | 0,25 | 0,39 | curry-z-ciecierzyca (3), szakszuka (0), kuskus-z-warzywami-i-ciecierzyca (0) |
| śródziemnomorskie smaki | 0,60 | 0,25 | salatka-ziemniaczana-z-makrela (0), dorsz-pieczony-z-ziemniakami (0), kanapki-z-pasta-z-makreli (0) |
| sushi | - | - | tortilla-z-kurczakiem (0), losos-pieczony-z-ryzem (0), tofu-z-warzywami-i-ryzem (0) |
| sernik | - | - | zupa-krem-z-dyni (0), dorsz-pieczony-z-ziemniakami (0), krem-z-burakow (0) |
| pierogi ruskie | - | - | peczotto-z-pieczarkami (0), nalesniki-z-twarogiem (0), kurczak-pieczony-z-warzywami (0) |
| wymiana opon w samochodzie | - | - | omlet-na-slodko-z-jablkiem (0), salatka-z-pieczona-dynia (0), omlet-ze-szpinakiem-i-feta (0) |
