# Wyszukiwanie pełnotekstowe

Plik tworzy profil `evaluate`, nie edytuj go ręcznie. Opis miar: `docs/ewaluacja.md`.

- data: 2026-12-31, commit: ccce068
- filtr SQL: warunki z `queries.json`, odczytane z zapytań przez człowieka
- szukane w: tytule, składnikach i opisie, w tej kolejności ważności
- czas całego zapytania: p50 2 ms, p95 4 ms

## Wyniki
| Zapytania | Liczba | Recall@20 | nDCG@10 | MRR@10 |
|---|---|---|---|---|
| część `test` (do raportu) | 18 | 0,728 | 0,692 | 0,694 |
| część `dev` (do ulepszania) | 26 | 0,676 | 0,650 | 0,712 |
| wszystkie: proste | 14 | 0,924 | 0,944 | 1,000 |
| wszystkie: z kilkoma warunkami | 14 | 0,886 | 0,783 | 0,821 |
| wszystkie: z negacją | 8 | 0,667 | 0,645 | 0,688 |
| wszystkie: nieprecyzyjne | 8 | 0,000 | 0,000 | 0,000 |

## Punkty najlepszego wyniku
Pokazują, czy po samych punktach da się poznać, że nie mamy pasującego przepisu. 0 oznacza brak wyników.
Skala zależy od sposobu wyszukiwania, więc nie porównuj jej między raportami.

| Zapytania z `dev` | Najniższe | Mediana | Najwyższe |
|---|---|---|---|
| z pasującym przepisem | 0,000 | 0,226 | 0,679 |
| bez pasującego przepisu | 0,000 | 0,000 | 0,000 |

## Zapytania z części `dev`
Szczegółów części `test` celowo nie ma, żeby niczego pod nią nie stroić.

| Zapytanie | Recall@20 | nDCG@10 | Pierwsze trzy wyniki (ocena) |
|---|---|---|---|
| zupa pomidorowa | 1,00 | 0,97 | zupa-pomidorowa-z-ryzem (3), zupa-ogorkowa (0), spaghetti-z-soczewica (0) |
| naleśniki | 1,00 | 0,92 | nalesniki-z-twarogiem (3) |
| kurczak | 1,00 | 1,00 | kurczak-z-ryzem-i-brokulem (3), kurczak-w-mleku-kokosowym (3), makaron-z-kurczakiem-i-brokulem (3) |
| danie z łososiem | 1,00 | 0,92 | makaron-z-lososiem-i-szpinakiem (3), losos-pieczony-z-ryzem (3) |
| sałatka | 0,83 | 0,95 | salatka-grecka (3), salatka-z-tunczykiem-i-fasola (3), salatka-z-pieczona-dynia (3) |
| coś z buraków | 1,00 | 1,00 | krem-z-burakow (3), salatka-z-burakiem-i-orzechami (3) |
| owsianka | 1,00 | 0,93 | owsianka-z-jablkiem (3), owsianka-z-bananem-i-kakao (3), owsianka-z-jagodami (3) |
| krewetki | 1,00 | 1,00 | makaron-z-krewetkami (3) |
| szybki obiad z rybą | 0,25 | 0,29 | dorsz-pieczony-z-ziemniakami (1), dorsz-w-pomidorach (3) |
| wegańska zupa | 0,75 | 0,61 | zupa-ogorkowa (0), zupa-pomidorowa-z-ryzem (3), zupa-z-czerwonej-soczewicy (3) |
| makaron z warzywami, bezmięsny | 1,00 | 0,68 | makaron-z-lososiem-i-szpinakiem (1), makaron-z-cukinia-i-feta (3), makaron-z-kurczakiem-i-brokulem (0) |
| kolacja z jajkami w 15 minut | 1,00 | 1,00 | tosty-z-awokado-i-jajkiem (3), omlet-ze-szpinakiem-i-feta (3), jajecznica-z-pieczarkami (3) |
| zupa krem na kolację | 1,00 | 0,82 | zupa-pomidorowa-z-ryzem (2), zupa-krem-z-dyni (3), zupa-z-czerwonej-soczewicy (1) |
| sałatka z fetą | 1,00 | 0,97 | salatka-z-pieczona-dynia (3), salatka-z-burakiem-i-orzechami (3), salatka-grecka (3) |
| ciepła kolacja wegetariańska do 30 minut | 0,91 | 0,72 | szakszuka (3), dorsz-w-pomidorach (0), placki-z-cukinii (3) |
| obiad z wołowiną dla czterech osób | 0,50 | 0,64 | chili-z-fasola (3), gulasz-wolowy (3) |
| obiad bez mięsa i ryb | 0,00 | 0,00 | chili-z-fasola (0), spaghetti-bolonskie (0), klopsiki-w-sosie-pomidorowym (0) |
| makaron bez śmietany | 1,00 | 1,00 | makaron-z-cukinia-i-feta (3), makaron-z-krewetkami (3), lazanki-z-kapusta-i-pieczarkami (3) |
| sałatka bez sera | 1,00 | 1,00 | salatka-z-tunczykiem-i-fasola (3), salatka-ziemniaczana-z-makrela (3) |
| obiad z kurczakiem bez glutenu | 1,00 | 1,00 | kurczak-w-mleku-kokosowym (3), kurczak-pieczony-z-warzywami (3) |
| ryba na obiad bez glutenu | 0,33 | 0,47 | dorsz-pieczony-z-ziemniakami (3) |
| coś lekkiego na kolację | 0,00 | 0,00 |  |
| tradycyjny polski obiad | 0,00 | 0,00 |  |
| coś dla dzieci | 0,00 | 0,00 |  |
| danie w stylu azjatyckim | 0,00 | 0,00 |  |
| śródziemnomorskie smaki | 0,00 | 0,00 |  |
| sushi | - | - |  |
| sernik | - | - |  |
| pierogi ruskie | - | - |  |
| wymiana opon w samochodzie | - | - |  |
