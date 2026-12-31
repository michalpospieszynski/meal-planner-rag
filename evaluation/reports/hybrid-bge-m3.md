# Wyszukiwanie hybrydowe (RRF)

Plik tworzy profil `evaluate`, nie edytuj go ręcznie. Opis miar: `docs/ewaluacja.md`.

- data: 2026-12-31, commit: ca8abf0 i niezapisane zmiany
- filtr SQL: warunki z `queries.json`, odczytane z zapytań przez człowieka
- słowa szukane w: tytule, składnikach i opisie, w tej kolejności ważności
- model embeddingów: `bge-m3`
- wektor przepisu obejmuje: tytuł i opis
- tekst przed zapytaniem: brak
- czas całego zapytania: p50 32 ms, p95 37 ms

## Wyniki
| Zapytania | Liczba | Recall@20 | nDCG@10 | MRR@10 |
|---|---|---|---|---|
| część `test` (do raportu) | 18 | 0,847 | 0,822 | 0,852 |
| część `dev` (do ulepszania) | 26 | 0,877 | 0,785 | 0,869 |
| wszystkie: proste | 14 | 0,964 | 0,974 | 1,000 |
| wszystkie: z kilkoma warunkami | 14 | 0,982 | 0,891 | 0,929 |
| wszystkie: z negacją | 8 | 1,000 | 0,960 | 1,000 |
| wszystkie: nieprecyzyjne | 8 | 0,351 | 0,178 | 0,365 |

## Punkty najlepszego wyniku
Pokazują, czy po samych punktach da się poznać, że nie mamy pasującego przepisu. 0 oznacza brak wyników.
Skala zależy od sposobu wyszukiwania, więc nie porównuj jej między raportami.

| Zapytania z `dev` | Najniższe | Mediana | Najwyższe |
|---|---|---|---|
| z pasującym przepisem | 0,016 | 0,033 | 0,033 |
| bez pasującego przepisu | 0,016 | 0,016 | 0,016 |

## Zapytania z części `dev`
Szczegółów części `test` celowo nie ma, żeby niczego pod nią nie stroić.

| Zapytanie | Recall@20 | nDCG@10 | Pierwsze trzy wyniki (ocena) |
|---|---|---|---|
| zupa pomidorowa | 1,00 | 1,00 | zupa-pomidorowa-z-ryzem (3), zupa-z-czerwonej-soczewicy (1), zupa-ogorkowa (0) |
| naleśniki | 1,00 | 1,00 | nalesniki-z-twarogiem (3), placuszki-bananowe (1), zupa-krem-z-brokulow (0) |
| kurczak | 1,00 | 1,00 | kurczak-z-ryzem-i-brokulem (3), kurczak-pieczony-z-warzywami (3), kurczak-w-mleku-kokosowym (3) |
| danie z łososiem | 1,00 | 1,00 | makaron-z-lososiem-i-szpinakiem (3), losos-pieczony-z-ryzem (3), dorsz-w-pomidorach (1) |
| sałatka | 0,83 | 0,95 | salatka-z-pieczona-dynia (3), salatka-grecka (3), salatka-z-burakiem-i-orzechami (3) |
| coś z buraków | 1,00 | 1,00 | krem-z-burakow (3), salatka-z-burakiem-i-orzechami (3), hummus-z-warzywami (0) |
| owsianka | 1,00 | 0,98 | owsianka-z-bananem-i-kakao (3), owsianka-z-jablkiem (3), owsianka-z-jagodami (3) |
| krewetki | 1,00 | 1,00 | makaron-z-krewetkami (3), twarozek-z-rzodkiewka (0), klopsiki-w-sosie-pomidorowym (0) |
| szybki obiad z rybą | 0,75 | 0,48 | dorsz-pieczony-z-ziemniakami (1), dorsz-w-pomidorach (3), makaron-z-krewetkami (1) |
| wegańska zupa | 1,00 | 0,83 | kapusniak (3), zupa-pomidorowa-z-ryzem (3), zupa-z-czerwonej-soczewicy (3) |
| makaron z warzywami, bezmięsny | 1,00 | 0,71 | makaron-z-lososiem-i-szpinakiem (1), lazanki-z-kapusta-i-pieczarkami (3), makaron-z-krewetkami (1) |
| kolacja z jajkami w 15 minut | 1,00 | 1,00 | tosty-z-awokado-i-jajkiem (3), jajecznica-z-pieczarkami (3), omlet-ze-szpinakiem-i-feta (3) |
| zupa krem na kolację | 1,00 | 0,82 | zupa-pomidorowa-z-ryzem (2), krem-z-burakow (3), zupa-z-czerwonej-soczewicy (1) |
| sałatka z fetą | 1,00 | 0,97 | salatka-z-pieczona-dynia (3), salatka-z-burakiem-i-orzechami (3), salatka-grecka (3) |
| ciepła kolacja wegetariańska do 30 minut | 1,00 | 0,86 | szakszuka (3), omlet-ze-szpinakiem-i-feta (3), zupa-krem-z-brokulow (3) |
| obiad z wołowiną dla czterech osób | 1,00 | 0,92 | chili-z-fasola (3), gulasz-wolowy (3), kurczak-z-ryzem-i-brokulem (0) |
| obiad bez mięsa i ryb | 1,00 | 1,00 | kuskus-z-warzywami-i-ciecierzyca (3), spaghetti-z-soczewica (3), tofu-z-warzywami-i-ryzem (3) |
| makaron bez śmietany | 1,00 | 1,00 | makaron-z-cukinia-i-feta (3), lazanki-z-kapusta-i-pieczarkami (3), makaron-z-krewetkami (3) |
| sałatka bez sera | 1,00 | 1,00 | salatka-ziemniaczana-z-makrela (3), salatka-z-tunczykiem-i-fasola (3), tortilla-z-kurczakiem (0) |
| obiad z kurczakiem bez glutenu | 1,00 | 1,00 | kurczak-pieczony-z-warzywami (3), kurczak-w-mleku-kokosowym (3), gulasz-wolowy (0) |
| ryba na obiad bez glutenu | 1,00 | 0,79 | dorsz-pieczony-z-ziemniakami (3), chili-z-fasola (0), gulasz-wolowy (0) |
| coś lekkiego na kolację | 0,45 | 0,17 | twarozek-z-rzodkiewka (2), nalesniki-z-twarogiem (0), szakszuka (0) |
| tradycyjny polski obiad | 0,80 | 0,18 | krem-z-burakow (0), losos-pieczony-z-ryzem (0), spaghetti-bolonskie (0) |
| coś dla dzieci | 0,47 | 0,50 | nalesniki-z-twarogiem (3), kulki-owsiane (2), jajka-na-miekko-z-rzodkiewka (0) |
| danie w stylu azjatyckim | 0,00 | 0,00 | salatka-z-pieczona-dynia (0), zupa-krem-z-dyni (0), dorsz-pieczony-z-ziemniakami (0) |
| śródziemnomorskie smaki | 0,50 | 0,25 | dorsz-pieczony-z-ziemniakami (0), salatka-ziemniaczana-z-makrela (0), makaron-z-krewetkami (3) |
| sushi | - | - | szakszuka (0), makaron-z-lososiem-i-szpinakiem (0), kuskus-z-warzywami-i-ciecierzyca (0) |
| sernik | - | - | dorsz-pieczony-z-ziemniakami (0), kurczak-pieczony-z-warzywami (0), salatka-grecka (0) |
| pierogi ruskie | - | - | prazona-ciecierzyca (0), twarozek-z-jagodami (0), dorsz-pieczony-z-ziemniakami (0) |
| wymiana opon w samochodzie | - | - | kotlet-schabowy (0), omlet-ze-szpinakiem-i-feta (0), makaron-z-cukinia-i-feta (0) |
