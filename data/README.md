# Dane

- `recipes.json`: przepisy napisane przez Claude, nikt ich jeszcze nie ugotował
- `ingredients.json`: alergeny składników, sprawdzone przez autora projektu, bez porównania z etykietami;
  `possibleAllergens` to alergeny, które zawierają tylko produkty niektórych producentów;
  `foodGroups` to grupy wykluczane w dietach (mięso, ryby, owoce morza, nabiał, sery, jajka, miód);
  `gramsPerPiece` to szacunkowa waga jednej sztuki
- `products.json`: produkty z Biedronki i Lidla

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
