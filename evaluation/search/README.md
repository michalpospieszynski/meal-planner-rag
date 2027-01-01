# Zbiór testowy wyszukiwania

50 zapytań do 70 przepisów z `evaluation/search/recipes.json`. Plik dla programu to `queries.json`, tabele niżej są do czytania.
Zapytania i oceny ułożył Claude 2026-12-30, przed uruchomieniem na nich jakiegokolwiek wyszukiwania.
Autor je zatwierdził. Oceny 10 przekąsek z kroku 5e (2026-12-31) dopisał Claude według tych samych zasad, przed pomiarem;
zatwierdza je autor w pull requeście.

## Zasady ocen
- 3: dokładnie to, o co chodzi; 2: dobry wybór; 1: luźno powiązany; 0: nie pasuje (nie wpisujemy go do pliku)
- złamany twardy warunek (dieta, wykluczony składnik, podany limit czasu, pora posiłku) to zawsze 0
- "szybki" bez podanego limitu nie jest twardym warunkiem
- "bezmięsny" dopuszcza ryby i owoce morza (najwyżej 1), "bez mięsa i ryb" nie
- liczą się tylko dane przepisu: składniki, alergeny, czas, porcje i posiłki

## Podział
- `dev` (30 zapytań): do ulepszania wyszukiwania
- `test` (20 zapytań, w tabelach oznaczone `*`): tylko do raportu, nie wolno pod nie niczego stroić
- z każdych pięciu kolejnych zapytań danego rodzaju drugie i czwarte trafia do `test`

Gdy wyszukiwanie zwróci wysoko nieoceniony przepis, trzeba sprawdzić, czy to nie pominięcie w ocenach.
Zmiana ocen wymaga ponownego zmierzenia wszystkich wariantów.

## Warunki do filtra SQL
Pole `filter` zawiera twarde warunki odczytane z zapytania przez człowieka. W aplikacji odczyta je model (krok 5.5),
więc pomiar zakłada bezbłędny odczyt. Zaproponował je Claude 2026-12-31, po zobaczeniu wyników wariantów A i B bez filtrów.
Diety i grupy doszły w kroku 4.1b, także po zobaczeniu wyników. "Bezmięsny" wyklucza tylko mięso, bo dopuszcza ryby.
"Szybki" i liczba osób nie są twardym warunkiem. Test pilnuje, żeby filtr nie odrzucał żadnego ocenionego przepisu.

| Zapytanie | Posiłek | Czas | Dieta | Bez grup | Bez alergenów | Bez składników |
|---|---|---|---|---|---|---|
| szybki obiad z rybą | obiad | - | - | - | - | - |
| śniadanie na słodko do 15 minut * | śniadanie | do 15 min | - | - | - | - |
| wegańska zupa | - | - | wegańska | - | - | - |
| wegański obiad z ryżem * | obiad | - | wegańska | - | - | - |
| makaron z warzywami, bezmięsny | - | - | - | mięso | - | - |
| kolacja z jajkami w 15 minut | kolacja | do 15 min | - | - | - | - |
| obiad z kurczakiem i ryżem * | obiad | - | - | - | - | - |
| zupa krem na kolację | kolacja | - | - | - | - | - |
| obiad z mięsem mielonym i pomidorami * | obiad | - | - | - | - | - |
| ciepła kolacja wegetariańska do 30 minut | kolacja | do 30 min | wegetariańska | - | - | - |
| obiad z wołowiną dla czterech osób | obiad | - | - | - | - | - |
| śniadanie z bananem i kakao * | śniadanie | - | - | - | - | - |
| obiad bez mięsa i ryb | obiad | - | - | mięso, ryby, owoce morza | - | - |
| śniadanie bez mleka i jego przetworów * | śniadanie | - | - | - | mleko | - |
| makaron bez śmietany | - | - | - | - | - | śmietana |
| zupa bez ziemniaków * | - | - | - | - | - | ziemniaki |
| sałatka bez sera | - | - | - | sery | - | - |
| obiad z kurczakiem bez glutenu | obiad | - | - | - | gluten | - |
| danie z jajkami bez chleba * | - | - | - | - | - | chleb żytni |
| ryba na obiad bez glutenu | obiad | - | - | - | gluten | - |
| coś lekkiego na kolację | kolacja | - | - | - | - | - |
| tradycyjny polski obiad | obiad | - | - | - | - | - |

## Zapytania i oceny
### Proste

| Zapytanie | 3: idealnie | 2: dobrze | 1: luźno |
|---|---|---|---|
| zupa pomidorowa | Zupa pomidorowa z ryżem | - | Zupa z czerwonej soczewicy |
| jajecznica * | Jajecznica z pieczarkami; Jajecznica ze szczypiorkiem | - | Omlet ze szpinakiem i fetą; Szakszuka; Tofucznica z pomidorem |
| naleśniki | Naleśniki z twarogiem i miodem | - | Placuszki bananowe z jogurtem |
| coś z pieczarkami * | Jajecznica z pieczarkami; Makaron z kapustą i pieczarkami; Pęczotto z pieczarkami; Schab w sosie pieczarkowym z pęczakiem | - | - |
| kurczak | Kurczak pieczony z ziemniakami i marchewką; Kurczak w mleku kokosowym; Kurczak z ryżem i brokułem; Makaron z kurczakiem i brokułem; Tortilla z kurczakiem i surową kapustą | - | - |
| danie z łososiem | Łosoś pieczony z ryżem i brokułem; Makaron z łososiem i szpinakiem | - | Dorsz pieczony z ziemniakami i surówką; Dorsz w sosie pomidorowym z oliwkami |
| kanapki * | Kanapki z pastą jajeczną; Kanapki z pastą z fasoli i ogórkiem kiszonym; Kanapki z pastą z makreli | Tosty z awokado i jajkiem; Twarożek z rzodkiewką i pieczywem; Grzanki z awokado i pomidorem | Jajka na miękko z rzodkiewką i pieczywem |
| sałatka | Sałatka grecka z ciecierzycą; Sałatka z burakiem, fetą i orzechami; Sałatka z pieczoną dynią i fetą; Sałatka z tuńczykiem i fasolą; Sałatka ziemniaczana z wędzoną makrelą | Pomidory z mozzarellą i oliwkami | - |
| danie z soczewicą * | Spaghetti z sosem pomidorowym i soczewicą; Zupa z czerwonej soczewicy | - | - |
| coś z buraków | Krem z buraków; Sałatka z burakiem, fetą i orzechami | - | - |
| owsianka | Owsianka z bananem i kakao; Owsianka z jabłkiem i orzechami; Owsianka z jagodami i orzechami | - | Jaglanka kakaowa z bananem; Jaglanka z jabłkiem i rodzynkami; Jogurt z jabłkiem, płatkami i orzechami; Kulki owsiane z masłem orzechowym |
| coś z kapustą * | Kapuśniak z kiszonej kapusty; Kapusta duszona z fasolą i pomidorami; Makaron z kapustą i pieczarkami | Dorsz pieczony z ziemniakami i surówką; Kotlet schabowy z ziemniakami i surówką z kapusty; Tortilla z kurczakiem i surową kapustą | - |
| krewetki | Makaron z krewetkami i pomidorami | - | - |
| curry * | Curry z ciecierzycą i mlekiem kokosowym | Kurczak w mleku kokosowym | - |

### Z kilkoma warunkami

| Zapytanie | 3: idealnie | 2: dobrze | 1: luźno |
|---|---|---|---|
| szybki obiad z rybą | Dorsz w sosie pomidorowym z oliwkami; Łosoś pieczony z ryżem i brokułem; Makaron z łososiem i szpinakiem; Sałatka z tuńczykiem i fasolą | - | Dorsz pieczony z ziemniakami i surówką; Makaron z krewetkami i pomidorami |
| śniadanie na słodko do 15 minut * | Jogurt z jabłkiem, płatkami i orzechami; Owsianka z bananem i kakao; Owsianka z jabłkiem i orzechami; Owsianka z jagodami i orzechami | - | - |
| wegańska zupa | Kapuśniak z kiszonej kapusty; Krem z dyni z pestkami; Zupa pomidorowa z ryżem; Zupa z czerwonej soczewicy | - | - |
| wegański obiad z ryżem * | Curry z ciecierzycą i mlekiem kokosowym; Smażone tofu z warzywami i ryżem; Zupa pomidorowa z ryżem | - | Kapuśniak z kiszonej kapusty; Kapusta duszona z fasolą i pomidorami; Kuskus z warzywami i ciecierzycą; Makaron z kapustą i pieczarkami; Spaghetti z sosem pomidorowym i soczewicą; Krem z dyni z pestkami; Zupa z czerwonej soczewicy |
| makaron z warzywami, bezmięsny | Makaron z kapustą i pieczarkami; Makaron z cukinią i fetą; Spaghetti z sosem pomidorowym i soczewicą | - | Makaron z krewetkami i pomidorami; Makaron z łososiem i szpinakiem |
| kolacja z jajkami w 15 minut | Jajecznica z pieczarkami; Jajecznica ze szczypiorkiem; Omlet ze szpinakiem i fetą; Tosty z awokado i jajkiem | - | - |
| obiad z kurczakiem i ryżem * | Kurczak w mleku kokosowym; Kurczak z ryżem i brokułem | - | Kurczak pieczony z ziemniakami i marchewką; Makaron z kurczakiem i brokułem; Tortilla z kurczakiem i surową kapustą |
| zupa krem na kolację | Krem z buraków; Krem z brokułów; Krem z dyni z pestkami | Zupa pomidorowa z ryżem | Zupa z czerwonej soczewicy |
| obiad z mięsem mielonym i pomidorami * | Chili z wołowiną i fasolą; Klopsiki w sosie pomidorowym z kaszą gryczaną; Spaghetti bolońskie | - | - |
| sałatka z fetą | Sałatka grecka z ciecierzycą; Sałatka z burakiem, fetą i orzechami; Sałatka z pieczoną dynią i fetą | - | Pomidory z mozzarellą i oliwkami |
| ciepła kolacja wegetariańska do 30 minut | Jajecznica z pieczarkami; Jajecznica ze szczypiorkiem; Kuskus z warzywami i ciecierzycą; Makaron z cukinią i fetą; Omlet ze szpinakiem i fetą; Placki z cukinii z sosem jogurtowym; Szakszuka; Smażone tofu z warzywami i ryżem; Tofucznica z pomidorem; Krem z brokułów | Tosty z awokado i jajkiem | - |
| dorsz z ziemniakami * | Dorsz pieczony z ziemniakami i surówką | - | Dorsz w sosie pomidorowym z oliwkami |
| obiad z wołowiną dla czterech osób | Chili z wołowiną i fasolą; Gulasz wołowy z kaszą gryczaną; Klopsiki w sosie pomidorowym z kaszą gryczaną; Spaghetti bolońskie | - | - |
| śniadanie z bananem i kakao * | Jaglanka kakaowa z bananem; Owsianka z bananem i kakao | - | Placuszki bananowe z jogurtem |

### Z negacją

| Zapytanie | 3: idealnie | 2: dobrze | 1: luźno |
|---|---|---|---|
| obiad bez mięsa i ryb | Curry z ciecierzycą i mlekiem kokosowym; Kapuśniak z kiszonej kapusty; Kapusta duszona z fasolą i pomidorami; Krem z buraków; Krupnik z kaszą pęczak; Kuskus z warzywami i ciecierzycą; Makaron z kapustą i pieczarkami; Makaron z cukinią i fetą; Pęczotto z pieczarkami; Placki z cukinii z sosem jogurtowym; Spaghetti z sosem pomidorowym i soczewicą; Smażone tofu z warzywami i ryżem; Krem z brokułów; Krem z dyni z pestkami; Zupa ogórkowa; Zupa pomidorowa z ryżem; Zupa z czerwonej soczewicy | - | - |
| śniadanie bez mleka i jego przetworów * | Hummus z warzywami do maczania; Jaglanka kakaowa z bananem; Jaglanka z jabłkiem i rodzynkami; Kanapki z pastą z fasoli i ogórkiem kiszonym; Szakszuka; Tofucznica z pomidorem; Tosty z awokado i jajkiem | - | - |
| makaron bez śmietany | Makaron z kapustą i pieczarkami; Makaron z cukinią i fetą; Makaron z krewetkami i pomidorami; Spaghetti bolońskie; Spaghetti z sosem pomidorowym i soczewicą | - | - |
| zupa bez ziemniaków * | Zupa pomidorowa z ryżem; Zupa z czerwonej soczewicy | - | - |
| sałatka bez sera | Sałatka z tuńczykiem i fasolą; Sałatka ziemniaczana z wędzoną makrelą | - | - |
| obiad z kurczakiem bez glutenu | Kurczak pieczony z ziemniakami i marchewką; Kurczak w mleku kokosowym | - | - |
| danie z jajkami bez chleba * | Omlet na słodko z jabłkiem i cynamonem; Omlet ze szpinakiem i fetą | - | Naleśniki z twarogiem i miodem; Placki z cukinii z sosem jogurtowym; Placuszki bananowe z jogurtem |
| ryba na obiad bez glutenu | Dorsz pieczony z ziemniakami i surówką; Łosoś pieczony z ryżem i brokułem; Sałatka z tuńczykiem i fasolą | - | - |

### Nieprecyzyjne

| Zapytanie | 3: idealnie | 2: dobrze | 1: luźno |
|---|---|---|---|
| coś lekkiego na kolację | Sałatka grecka z ciecierzycą; Sałatka z burakiem, fetą i orzechami; Sałatka z pieczoną dynią i fetą; Sałatka z tuńczykiem i fasolą | Hummus z warzywami do maczania; Krem z buraków; Kuskus z warzywami i ciecierzycą; Pomidory z mozzarellą i oliwkami; Twarożek z rzodkiewką i pieczywem; Krem z brokułów; Krem z dyni z pestkami | - |
| rozgrzewające danie na zimę * | Chili z wołowiną i fasolą; Curry z ciecierzycą i mlekiem kokosowym; Gulasz wołowy z kaszą gryczaną; Kapuśniak z kiszonej kapusty; Krupnik z kaszą pęczak; Krem z dyni z pestkami; Zupa ogórkowa; Zupa z czerwonej soczewicy | Kapusta duszona z fasolą i pomidorami; Krem z buraków; Krem z brokułów; Zupa pomidorowa z ryżem | Pieczone jabłka z rodzynkami i orzechami |
| tradycyjny polski obiad | Kapuśniak z kiszonej kapusty; Kotlet schabowy z ziemniakami i surówką z kapusty; Krupnik z kaszą pęczak; Makaron z kapustą i pieczarkami; Schab w sosie pieczarkowym z pęczakiem; Zupa ogórkowa; Zupa pomidorowa z ryżem | Dorsz pieczony z ziemniakami i surówką; Gulasz wołowy z kaszą gryczaną; Klopsiki w sosie pomidorowym z kaszą gryczaną | - |
| nie mam czasu, coś na szybko * | Jajecznica ze szczypiorkiem; Jajka na miękko z rzodkiewką i pieczywem; Jogurt z jabłkiem, płatkami i orzechami; Kanapki z pastą z fasoli i ogórkiem kiszonym; Owsianka z bananem i kakao; Pomidory z mozzarellą i oliwkami; Sałatka z tuńczykiem i fasolą; Twarożek z rzodkiewką i pieczywem; Koktajl bananowo-jagodowy; Jabłko z masłem orzechowym; Warzywa z dipem jogurtowym; Twarożek z jagodami i miodem; Koktajl kakaowy z bananem; Jogurt z bananem i pestkami dyni; Grzanki z awokado i pomidorem | Hummus z warzywami do maczania; Jajecznica z pieczarkami; Kanapki z pastą z makreli; Omlet ze szpinakiem i fetą; Owsianka z jabłkiem i orzechami; Owsianka z jagodami i orzechami; Sałatka grecka z ciecierzycą; Tofucznica z pomidorem; Tosty z awokado i jajkiem; Kulki owsiane z masłem orzechowym | - |
| coś dla dzieci | Klopsiki w sosie pomidorowym z kaszą gryczaną; Naleśniki z twarogiem i miodem; Placuszki bananowe z jogurtem; Spaghetti bolońskie; Zupa pomidorowa z ryżem | Kotlet schabowy z ziemniakami i surówką z kapusty; Makaron z kurczakiem i brokułem; Omlet na słodko z jabłkiem i cynamonem; Owsianka z bananem i kakao; Tortilla z kurczakiem i surową kapustą; Koktajl bananowo-jagodowy; Jabłko z masłem orzechowym; Twarożek z jagodami i miodem; Koktajl kakaowy z bananem; Pieczone jabłka z rodzynkami i orzechami; Jogurt z bananem i pestkami dyni; Kulki owsiane z masłem orzechowym | - |
| danie w stylu azjatyckim | Curry z ciecierzycą i mlekiem kokosowym; Kurczak w mleku kokosowym; Kurczak z ryżem i brokułem; Smażone tofu z warzywami i ryżem | - | - |
| dużo białka po treningu * | Dorsz pieczony z ziemniakami i surówką; Dorsz w sosie pomidorowym z oliwkami; Kurczak pieczony z ziemniakami i marchewką; Kurczak z ryżem i brokułem; Łosoś pieczony z ryżem i brokułem; Makaron z kurczakiem i brokułem; Makaron z łososiem i szpinakiem; Sałatka z tuńczykiem i fasolą; Tortilla z kurczakiem i surową kapustą; Twarożek z rzodkiewką i pieczywem | Jajecznica z pieczarkami; Jajecznica ze szczypiorkiem; Kurczak w mleku kokosowym; Omlet ze szpinakiem i fetą; Schab w sosie pieczarkowym z pęczakiem; Smażone tofu z warzywami i ryżem; Tofucznica z pomidorem; Twarożek z jagodami i miodem | - |
| śródziemnomorskie smaki | Dorsz w sosie pomidorowym z oliwkami; Kuskus z warzywami i ciecierzycą; Makaron z cukinią i fetą; Makaron z krewetkami i pomidorami; Sałatka grecka z ciecierzycą; Pomidory z mozzarellą i oliwkami | Hummus z warzywami do maczania; Spaghetti bolońskie; Spaghetti z sosem pomidorowym i soczewicą; Szakszuka | Prażona ciecierzyca z papryką |

### Bez pasującego przepisu

| Zapytanie | 3: idealnie | 2: dobrze | 1: luźno |
|---|---|---|---|
| sushi | - | - | - |
| pizza * | - | - | - |
| sernik | - | - | - |
| danie z kaczką * | - | - | - |
| pierogi ruskie | - | - | - |
| wymiana opon w samochodzie | - | - | - |
