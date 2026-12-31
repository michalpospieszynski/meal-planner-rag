"""Tworzy nutrition.json: wartości odżywcze 100 g każdego składnika z ingredients.json.

Użycie: python -I data/build_nutrition.py KATALOG
W katalogu mają być dwa archiwa JSON z https://fdc.nal.usda.gov/download-datasets:
Foundation Foods 2026-10-29 i SR Legacy 2018-04.
"""
import json
import pathlib
import sys
import zipfile

DATA = pathlib.Path(__file__).resolve().parent
ARCHIVES = ["FoodData_Central_foundation_food_json_2026-10-29.zip", "FoodData_Central_sr_legacy_food_json_2018-04.zip"]
PROTEIN, FAT, CARBOHYDRATE, FIBRE = "203", "204", "205", "291"
# Nowsze pozycje Foundation Foods mają energię pod numerem 957.
ENERGY = ("208", "957")
# USDA nie podaje energii i tłuszczu soli i wody.
WITHOUT_ENERGY = {173468, 173647}

# Numer składnika w USDA i jednostka, w której go zapisujemy.
MICRONUTRIENTS = {
    "CALCIUM": ("301", "mg"), "IRON": ("303", "mg"), "MAGNESIUM": ("304", "mg"), "POTASSIUM": ("306", "mg"),
    "VITAMIN_C": ("401", "mg"), "FOLATE": ("417", "µg"), "VITAMIN_B12": ("418", "µg"), "VITAMIN_D": ("328", "µg"),
}

# Składnik -> numer FDC wybrany ręcznie, najbliższy produktowi z polskiego sklepu.
USDA = {
    "chleb żytni": 172684, "dorsz": 171955, "feta": 173420, "jajko": 171287, "jogurt naturalny": 171284,
    "makaron pszenny": 168927, "masło": 173430, "mleko": 172217, "mąka pszenna": 169761, "orzechy włoskie": 170187,
    "płatki owsiane": 173904, "sos sojowy": 174277, "napój owsiany": 2257046, "bułka tarta": 174928,
    "kasza pęczak": 170284, "łosoś": 175167, "tuńczyk z puszki": 171986, "masło orzechowe": 172470,
    "musztarda": 172234, "śmietana": 171257, "tahini": 170189, "tofu": 172475, "krewetki": 175179,
    "kuskus": 169699, "mozzarella": 170845, "seler korzeniowy": 170400, "tortilla pszenna": 167535,
    "brokuł": 170379, "cebula": 170000, "cebula czerwona": 170000, "ciecierzyca z puszki": 173800,
    "cukinia": 169291, "cynamon": 171320, "cytryna": 167746, "czosnek": 169230, "dynia": 168448,
    "fasola czerwona z puszki": 174285, "gałka muszkatołowa": 171326, "jabłko": 171688, "kapusta biała": 169975,
    "koperek": 172233, "kukurydza z puszki": 169214, "kumin": 170923, "marchew": 170393, "miód": 169640,
    "mięso mielone wołowe": 174036, "ogórek": 168409, "olej rzepakowy": 172336, "oliwa z oliwek": 171413,
    "oliwki": 169094, "oregano": 171328, "papryka": 170108, "papryka w proszku": 171329, "pestki dyni": 170556,
    "pieprz": 170931, "pierś z kurczaka": 171077, "pomidor": 170457, "pomidory krojone z puszki": 170051,
    "ryż": 168877, "rzodkiewka": 169276, "soczewica czerwona": 174284, "szczypiorek": 169994, "sól": 173468,
    "woda": 173647, "ziemniaki": 170026, "kakao": 169593, "rodzynki": 168165, "mleko kokosowe": 170173,
    "kasza jaglana": 169702, "kasza gryczana": 170685, "ogórki kiszone": 168558, "banan": 173944,
    "szpinak": 168462, "kurkuma": 172231, "imbir": 169231, "wołowina gulaszowa": 171206, "pieczarki": 169251,
    "natka pietruszki": 170416, "awokado": 171706, "buraki": 169145, "jagody mrożone": 173949,
    "kapusta kiszona": 169279, "schab": 168230,
}

# USDA nie ma tych produktów, więc wartości są z etykiet w Open Food Facts, odczytanych 2026-12-31.
LABELS = {
    "twaróg": ("5900820009076", "Twaróg Klinek półtłusty", 117, 17, 4, 3.7, 0),
    "makrela wędzona": ("2852676001953", "Nautica Makrela filety wędzone na gorąco", 332, 20.7, 27.7, 0, 0),
}

# Objętość kubka USDA w mililitrach.
CUP = 236.588
# USDA nie podaje wagi kubka napoju owsianego.
DENSITY_ESTIMATES = {"napój owsiany": 1.0, "woda": 1.0}


def load_foods(directory):
    wanted = set(USDA.values())
    foods = {}
    for name in ARCHIVES:
        with zipfile.ZipFile(pathlib.Path(directory) / name) as archive:
            content = json.loads(archive.read(archive.namelist()[0]))
        for food in next(iter(content.values())):
            if food["fdcId"] in wanted:
                foods[food["fdcId"]] = food
    return foods


def from_usda(food):
    amounts = {item["nutrient"]["number"]: item.get("amount") for item in food["foodNutrients"] if "nutrient" in item}
    energy = next((amounts[number] for number in ENERGY if amounts.get(number) is not None), None)
    protein, fat, carbohydrate, fibre = (amounts.get(number) for number in (PROTEIN, FAT, CARBOHYDRATE, FIBRE))
    if food["fdcId"] in WITHOUT_ENERGY:
        energy, fat = 0, 0
    if None in (energy, protein, fat, carbohydrate):
        sys.exit(f"Brak energii lub makroskładnika: {food['description']}")
    if fibre is None:
        print(f"Brak błonnika, przyjęto 0: {food['description']}")
        fibre = 0
    # USDA wlicza błonnik do węglowodanów, a etykiety w UE nie.
    return energy, protein, fat, max(0, carbohydrate - fibre), fibre


def micronutrients(food):
    """Pomija wartości, których USDA nie podaje, bo brak danych to nie zero."""
    found = {}
    items = {item["nutrient"]["number"]: item for item in food["foodNutrients"] if "nutrient" in item}
    for name, (number, unit) in MICRONUTRIENTS.items():
        item = items.get(number)
        if item is None or item.get("amount") is None:
            print(f"Brak {name}: {food['description']}")
            continue
        if item["nutrient"]["unitName"] != unit:
            sys.exit(f"Inna jednostka {name}: {food['description']}")
        found[name] = round(item["amount"], 2)
    return found


def check(entry):
    """Wypisuje pozycje, w których energia nie zgadza się z makroskładnikami (4/9/4/2 kcal na gram) albo suma przekracza 100 g."""
    macros = [entry[key] for key in ("protein", "fat", "carbohydrates", "fibre")]
    expected = sum(amount * factor for amount, factor in zip(macros, (4, 9, 4, 2)))
    if abs(expected - entry["energyKcal"]) > max(15, expected / 10) or sum(macros) > 101:
        print(f"Do sprawdzenia: {entry['ingredient']}, {entry['energyKcal']} kcal, z makroskładników {expected:.0f}")


def density(name, food):
    if name in DENSITY_ESTIMATES:
        return DENSITY_ESTIMATES[name]
    cup = next(portion["gramWeight"] for portion in food["foodPortions"] if portion.get("modifier") == "cup")
    return round(cup / CUP, 3)


def main():
    ingredients = [item["name"] for item in json.loads((DATA / "ingredients.json").read_text(encoding="utf8"))]
    recipes = json.loads((DATA / "recipes.json").read_text(encoding="utf8"))
    liquids = {item["name"] for recipe in recipes for item in recipe["ingredients"] if item["unit"] == "MILLILITRE"}
    if set(ingredients) != USDA.keys() | LABELS.keys():
        sys.exit(f"Różnica w składnikach: {set(ingredients) ^ (USDA.keys() | LABELS.keys())}")

    foods = load_foods(sys.argv[1])
    result = []
    for name in ingredients:
        if name in LABELS:
            source_id, source_name, *values = LABELS[name]
            source = "OPEN_FOOD_FACTS"
            # Etykiety ich nie podają.
            micros = {}
        else:
            food = foods[USDA[name]]
            source, source_id, source_name = "USDA", str(food["fdcId"]), food["description"]
            values = from_usda(food)
            micros = micronutrients(food)
        entry = {"ingredient": name}
        keys = ("energyKcal", "protein", "fat", "carbohydrates", "fibre")
        entry.update({key: round(value, 2) for key, value in zip(keys, values)})
        if name in liquids:
            entry["gramsPerMillilitre"] = density(name, foods[USDA[name]])
        entry["micronutrients"] = micros
        entry.update({"source": source, "sourceId": source_id, "sourceName": source_name})
        check(entry)
        result.append(entry)
    lines = ",\n".join("  " + json.dumps(entry, ensure_ascii=False) for entry in result)
    (DATA / "nutrition.json").write_text(f"[\n{lines}\n]\n", encoding="utf8", newline="\n")
    print(f"Zapisano {len(result)} składników")


if __name__ == "__main__":
    main()
