# Wspólna baza: alergeny, składniki i przepisy

Status: wariant C przyjęty 2027-01-01 ([ADR 0014](adr/0014-wspolne-przepisy-ze-sprawdzonych-zrodel.md)). To nie jest porada prawna.
Autor dodał drugie źródło, blog `pysznieczyprzepysznie.pl`, i usunął 70 przepisów od Claude. Tabela „Co mamy” opisuje stan sprzed tej zmiany.

## Co mamy
| Dane | Stan | Czego brakuje |
|---|---|---|
| alergeny | wszystkie 14 grup z rozporządzenia UE 1169/2011 | przypisania do składników sprawdził autor, bez drugiego źródła |
| składniki | 178 z alergenami i wartościami odżywczymi, 346 produktów z dwóch sklepów | typowych składników z polskich przepisów |
| przepisy | 70, napisane przez Claude | nikt ich nie ugotował ani nie ocenił; nie mają pola ze źródłem |

## Przepisy: sprawdzone źródła
| Źródło | Ile | Warunki | Przydatność |
|---|---|---|---|
| [e-booki NFZ](https://diety.nfz.gov.pl/e-booki) | 26 pozycji na liście; w wiosennym 30 przepisów | [regulamin](https://diety.nfz.gov.pl/regulamin), IV.8: wolno przetwarzać bez zgody, z podaniem źródła i bez sprzedaży jako osobny produkt, o ile nie zaznaczono inaczej | najlepsza: po polsku, gramy i ml, czas, porcje, kalorie i makro; bez alergenów i ocen |
| [NCEZ](https://ncez.pzh.gov.pl/przepisy/) | 9 zup, innych kategorii nie policzono | [kopiowanie wymaga zgody](https://ncez.pzh.gov.pl/polityka-prywatnosci/) | dobra, po uzyskaniu zgody |
| blogi, np. `pysznieczyprzepysznie.pl` | dużo | zakaz kopiowania w stopce, potrzebna zgoda | dobra, po uzyskaniu zgody |
| [Wikibooks po angielsku](https://huggingface.co/datasets/gossminn/wikibooks-cookbook) | 3895 | CC BY-SA 4.0 | słaba: tłumaczenie; miary metryczne w 60 ze 150 sprawdzonych |
| [Wikibooks po polsku](https://pl.wikibooks.org/wiki/Książka_kucharska) | same zupy: 131 | CC BY-SA 4.0 | słaba: w 2 sprawdzonych brak czasu i porcji, w jednym także ilości |
| [Public Domain Recipes](https://github.com/ronaldl29/public-domain-recipes) | 448 | domena publiczna (Unlicense) | średnia: tłumaczenie; miary metryczne w 16 z 40 sprawdzonych |

Odrzucone:
- [NHS Healthier Families](https://www.nhs.uk/healthier-families/terms-and-conditions/): własny regulamin, tylko użytek osobisty
- [RecipeNLG](https://huggingface.co/datasets/mbien/recipe_nlg): tylko badania i edukacja, niekomercyjnie
- zbiory z Food.com i Allrecipes: pobrane z cudzych serwisów; licencja osoby, która je zebrała, nie daje praw do treści
- [TheMealDB](https://www.themealdb.com/terms_of_use.php): po angielsku, pełna lista tylko dla płacących

Sama lista składników zwykle nie jest utworem, ale opis przygotowania może nim być
([prawo.pl](https://www.prawo.pl/biznes/przepisy-kulinarne-a-prawo-wlasnosci-intelektualnej,524471.html)), a hurtowe kopiowanie
może naruszać prawo do bazy danych ([C-762/19](https://www.twobirds.com/en/insights/2021/global/cv-online-latvia-complicating-database-right-enforcement)).

### Blog pysznieczyprzepysznie.pl (2027-01-01)
- 871 wpisów; `robots.txt` nie zabrania automatycznego odczytu, ale stopka zabrania kopiowania tekstu i zdjęć
- 403 to posiłki bez wypieków i deserów, a 380 z nich ma listę składników i co najmniej 3 ilości
- z tych 403 czas podaje 334, a porcje 110; brakujące wartości aplikacja umie oszacować i oznaczyć
- ocen nie ma
- odczyt 380 przepisów przez Haiku to szacunkowo 0,40 USD (około 0,001 USD za przepis, `ewaluacja.md`)

## Oceny
Nie znaleziono polskiego zbioru przepisów z ocenami, który wolno wykorzystać. Propozycja: źródło, któremu można ufać, na start,
a potem własne oceny. Kciuki użytkowników już są w bazie (`recipe_rating`), ale działają tylko dla osoby, która je dała.

## Składniki i alergeny: sprawdzone źródła
| Źródło | Co daje | Licencja |
|---|---|---|
| [lista składników Open Food Facts](https://github.com/openfoodfacts/openfoodfacts-server/tree/main/taxonomies) | 1735 pozycji z polską nazwą, 523 z nich z kodem USDA lub CIQUAL; część alergenów | [ODbL](https://world.openfoodfacts.org/data) według strony projektu |
| [USDA FoodData Central](https://fdc.nal.usda.gov) | wartości odżywcze, używane już teraz | CC0 |
| [CIQUAL](https://www.anses.fr/en/content/new-enhanced-and-more-representative-version-ciqual-table) | 3484 produkty europejskie, 74 wartości | otwarta w wydaniu z 2016; dla wydania z 2025 do potwierdzenia |

Próba 2027-01-01: 146 z 178 naszych składników jest na liście Open Food Facts pod tą samą nazwą, w tym 44 z alergenem.
- 7 z tych 44 nie ma tam któregoś z naszych alergenów, np. gluten w bułce tartej i makaronie pszennym, jajka i gorczyca w majonezie
- 9 ma alergen, którego nie ma u nas. W 8 to skutek ogólnej kategorii, np. gluten w kaszy gryczanej; do sprawdzenia zostaje
  gorczyca przy chrzanie

Wniosek: ta lista nadaje się na drugą opinię, a nie na jedyne źródło. Pełnej bazy alergenów nikt nie zagwarantuje,
bo skład zależy od producenta. Ostrzeżenie „sprawdź etykietę” zostaje.

## Warianty
| Wariant | Za | Przeciw |
|---|---|---|
| A. duży import z angielskich zbiorów | tysiące przepisów | tłumaczenie, kubki i uncje, mało polskich dań, brak produktów w sklepach, nikt tego nie sprawdzi |
| B. kolejne przepisy od Claude | bez pytań o prawa, można celować w luki | nadal nikt ich nie ugotował |
| **C. e-booki NFZ, potem luki (polecany)** | po polsku, z gramami i kaloriami do porównania z naszym wyliczeniem | około 300 przepisów zamiast tysięcy; warto potwierdzić warunki w NFZ |

W wariancie C opis przygotowania piszemy krótko własnymi słowami, bez zdjęć, z nazwą źródła i linkiem. Pomijamy e-booki partnerów.
Składników przybywa tyle, ile wymagają przepisy. Cały import 1735 nazw dałby głównie pozycje bez produktów i wartości odżywczych.

## Kroki
1. Pytanie do NFZ, czy przepisy wolno pokazać w darmowej aplikacji i publicznym repozytorium. Treść przygotuje Claude, wysyła autor.
2. Alergeny: skrypt porównuje nasze dane z Open Food Facts, różnice rozstrzyga autor.
3. Źródło i licencja przy przepisie: w bazie, w imporcie i na stronie.
4. Próba na 30 przepisach z wiosennego e-booka z brakującymi składnikami i produktami. W próbce rozpoznaliśmy 52 ze 108 nazw;
   reszta to nowe składniki, odmiany nazw i błędy odczytu PDF. Kalorie z e-booka porównujemy z naszym wyliczeniem.
5. Ewaluacja na większej bazie: nowe przepisy trzeba ocenić dla 50 zapytań. Wyniki dla 70 przepisów zostają do porównania.
6. Pozostałe e-booki, do około 300 przepisów. Luki (np. wegańskie kolacje) uzupełniają blogi za zgodą albo Claude.
7. Wspólna ocena z kciuków: dania lubiane przez wiele osób mają pierwszeństwo, a często odrzucane trafiają na listę dla administratora.

Gotowe, gdy: każdy wspólny przepis ma źródło, każdy składnik ma alergeny z dwóch źródeł, a wyniki ewaluacji na większej bazie są zapisane.

Koszt modeli: kroki 1-5 bez płatnych wywołań, dane przygotowuje Claude w sesji. Druga opinia Opusa o alergenach 300 składników
to szacunkowo 3 USD (około 0,01 USD za składnik, na podstawie ADR 0012), do osobnej zgody.

## Do sprawdzenia
- czy „przetwarzać” w regulaminie NFZ obejmuje publikację i czy warunek dotyczy także plików PDF
- ile przepisów mają pozostałe e-booki; liczbę podaje tylko zimowy (24)
- aktualny tekst załącznika II: wersji z 2025 roku na EUR-Lex nie udało się odczytać
- pamięć i czas indeksowania na serwerze przy 300 przepisach
