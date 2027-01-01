# Dane

- `recipes.json`: wspólne przepisy; na razie pusty, czeka na przepisy ze sprawdzonych źródeł (ADR 0014).
  Przepisy testowe napisane przez Claude są w `evaluation/search/recipes.json`
- `ingredients.json`: alergeny składników, sprawdzone przez autora projektu, bez porównania z etykietami;
  jest tu też 93 składników, których nie ma w przepisach testowych, dla przepisów dodawanych przez użytkowników;
  `possibleAllergens` to alergeny, które zawierają tylko produkty niektórych producentów;
  `foodGroups` to grupy wykluczane w dietach (mięso, ryby, owoce morza, nabiał, sery, jajka, miód);
  `gramsPerPiece` to szacunkowa waga jednej sztuki; dla jajka, cytryny, papryki, banana i awokado to waga
  części jadalnej według USDA
- `products.json`: produkty z Biedronki i Lidla; cebula, czosnek, marchew, ziemniaki, buraki, pomidory i jabłka są
  na sztuki, bo sklepy sprzedają je luzem; wagę sztuki oszacował Claude
- `nutrition.json`: wartości odżywcze 100 g składnika, tworzone przez `build_nutrition.py`

## Wartości odżywcze
- źródło 176 składników: U.S. Department of Agriculture, Agricultural Research Service. FoodData Central, 2019.
  [fdc.nal.usda.gov](https://fdc.nal.usda.gov), domena publiczna (CC0 1.0); `sourceId` to numer FDC
- owoce liofilizowane są przeliczone ze świeżych przy założeniu 4% wody, bez witamin i składników mineralnych
- twaróg i makrela wędzona: etykiety z Open Food Facts (ODbL, jak niżej), bo USDA nie ma ich odpowiedników;
  dlatego cały `nutrition.json` jest udostępniany na licencji ODbL; `sourceId` to kod kreskowy
- pozycje USDA wybrał Claude, a sprawdza je autor; to typowe produkty amerykańskie, więc wartości są przybliżone
- `carbohydrates` nie zawiera błonnika, tak jak na etykietach w UE; USDA go wlicza, więc skrypt go odejmuje
- brak błonnika w źródle oznacza 0: krewetki, mleko kokosowe, twaróg
- `micronutrients`: `CALCIUM`, `IRON`, `MAGNESIUM`, `POTASSIUM` i `VITAMIN_C` w mg, `FOLATE`, `VITAMIN_B12` i `VITAMIN_D` w µg;
  brak pola oznacza, że źródło nie podaje wartości, a nie zero. Etykiety twarogu i makreli wędzonej nie podają żadnej,
  a w USDA brakuje części wartości krewetek, tuńczyka z puszki, napoju owsianego i jagód mrożonych
- `gramsPerMillilitre` pochodzi z wagi kubka w USDA; dla napoju owsianego przyjęto 1,0
- gdy USDA nie ma polskiego odpowiednika, wybrany jest podobny produkt: skrobia kukurydziana dla mąki ziemniaczanej
  i pasternak dla korzenia pietruszki
- wartości dotyczą produktu przed gotowaniem; mięso, warzywa i owoce to część jadalna

## Źródło i licencja produktów
`products.json` zawiera dane z [Open Food Facts](https://world.openfoodfacts.org), udostępnione na licencji
[Open Database License (ODbL) 1.0](https://opendatacommons.org/licenses/odbl/1-0/). Eksport z 2026-12-28.
Dane zostały zmienione: wybrane, przypisane do składników i uzupełnione o szacunki.
Plik `products.json` jest udostępniany na tej samej licencji.

- `estimated: false`: produkt z Open Food Facts, `barcode` to jego kod kreskowy. Dane wpisują tam użytkownicy,
  więc gramatura, sklep i dostępność mogą być nieaktualne.
- `estimated: true`: typowa wielkość opakowania oszacowana przez Claude, a nie konkretny produkt
- wielkość opakowania to masa po odsączeniu, jeśli źródło ją podaje
- cen nie ma: `price` i `priceDate` (dzień sprawdzenia ceny) można dopisać do każdego produktu
