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
PROTEIN, FAT, CARBOHYDRATE, FIBRE, WATER = "203", "204", "205", "291", "255"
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
    "cukier": 169655, "cukier puder": 169656, "cukier brązowy": 168833, "cukier waniliowy": 169655,
    "proszek do pieczenia": 172804, "soda oczyszczona": 175040, "drożdże suche": 175043,
    "drożdże świeże": 175042, "mąka ziemniaczana": 169698, "skrobia kukurydziana": 169698,
    "mąka kukurydziana": 168929, "mąka żytnia": 168886, "mąka pszenna pełnoziarnista": 168893,
    "żelatyna": 169599, "ekstrakt waniliowy": 173471, "mak": 171330, "wiórki kokosowe": 170170,
    "migdały": 170567, "orzechy laskowe": 170581, "orzechy nerkowca": 170162, "orzeszki ziemne": 172430,
    "pestki słonecznika": 170562, "sezam": 170150, "siemię lniane": 169414, "czekolada gorzka": 170273,
    "dżem": 169641, "śmietanka": 170858, "ser żółty": 171241, "parmezan": 170848, "serek śmietankowy": 173418,
    "jogurt grecki": 171304, "maślanka": 170874, "kefir": 170904, "udo z kurczaka": 173627,
    "mięso mielone wieprzowe": 167902, "pierś z indyka": 174515, "boczek wędzony": 168277, "szynka": 173864,
    "kiełbasa": 173879, "łosoś wędzony": 173687, "pstrąg": 173717, "por": 169246, "bakłażan": 169228,
    "kalafior": 169986, "fasolka szparagowa": 169961, "groszek mrożony": 170016, "kapusta pekińska": 169979,
    "sałata": 168429, "rukola": 169387, "bataty": 168482, "korzeń pietruszki": 170417, "seler naciowy": 169988,
    "cebula dymka": 170005, "papryczka chili": 170106, "koncentrat pomidorowy": 170459,
    "passata pomidorowa": 170460, "truskawki": 167762, "maliny": 167755, "borówki": 171711, "gruszka": 169118,
    "pomarańcza": 169097, "limonka": 168155, "śliwki": 169949, "mango": 169910, "winogrona": 174683,
    "żurawina suszona": 171723, "morele suszone": 173941, "śliwki suszone": 168162, "daktyle suszone": 171726,
    "bazylia suszona": 171317, "tymianek": 170938, "rozmaryn": 171333, "liść laurowy": 170917,
    "ziele angielskie": 171315, "majeranek": 170928, "curry": 170924, "ocet jabłkowy": 173469,
    "ocet balsamiczny": 172241, "majonez": 171009, "ketchup": 168556, "chrzan": 173472, "kapary": 172238,
    "fasola biała z puszki": 175204, "kasza bulgur": 170688, "kasza manna": 168933, "komosa ryżowa": 168874,
    "makaron ryżowy": 169742, "makaron pełnoziarnisty": 169738, "chleb pszenny": 174924,
}

# USDA nie ma tych owoców liofilizowanych. Liczymy je ze świeżych, bo liofilizacja usuwa prawie samą wodę.
FREEZE_DRIED = {
    "jagody liofilizowane": 171711, "mango liofilizowane": 169910, "truskawki liofilizowane": 167762,
    "maliny liofilizowane": 167755,
}
# Typowa ilość wody w owocach liofilizowanych, w procentach.
FREEZE_DRIED_WATER = 4

# USDA nie ma tych produktów, więc wartości są z etykiet w Open Food Facts, odczytanych 2026-12-31.
LABELS = {
    "twaróg": ("5900820009076", "Twaróg Klinek półtłusty", 117, 17, 4, 3.7, 0),
    "makrela wędzona": ("2852676001953", "Nautica Makrela filety wędzone na gorąco", 332, 20.7, 27.7, 0, 0),
}

# Objętość miar USDA w mililitrach.
MEASURES = {"cup": 236.588, "tbsp": 14.787, "tsp": 4.929}
# USDA nie podaje wagi kubka napoju owsianego.
DENSITY_ESTIMATES = {"napój owsiany": 1.0, "woda": 1.0}


def load_foods(directory):
    wanted = {*USDA.values(), *FREEZE_DRIED.values()}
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


def freeze_dried(values, food):
    water = next(item["amount"] for item in food["foodNutrients"] if item["nutrient"]["number"] == WATER)
    return [value * (100 - FREEZE_DRIED_WATER) / (100 - water) for value in values]


def density(name, food):
    """Zwraca None, gdy USDA nie podaje wagi żadnej z miar."""
    if name in DENSITY_ESTIMATES:
        return DENSITY_ESTIMATES[name]
    portions = [(portion.get("modifier") or "", portion) for portion in food["foodPortions"]
                if "pureed" not in (portion.get("modifier") or "")]
    exact = [(measure, portion) for measure in MEASURES for modifier, portion in portions if modifier == measure]
    # Np. "cup, whole", gdy nie ma samego "cup".
    similar = [(measure, portion) for modifier, portion in portions for measure in MEASURES if modifier.startswith(measure)]
    for measure, portion in exact + similar:
        return round(portion["gramWeight"] / portion.get("amount", 1) / MEASURES[measure], 3)
    return None


def main():
    ingredients = [item["name"] for item in json.loads((DATA / "ingredients.json").read_text(encoding="utf8"))]
    recipes = json.loads((DATA.parent / "evaluation/search/recipes.json").read_text(encoding="utf8"))
    used = {item["name"] for recipe in recipes for item in recipe["ingredients"]}
    liquids = {item["name"] for recipe in recipes for item in recipe["ingredients"] if item["unit"] == "MILLILITRE"}
    sources = USDA.keys() | LABELS.keys() | FREEZE_DRIED.keys()
    if set(ingredients) != sources:
        sys.exit(f"Różnica w składnikach: {set(ingredients) ^ sources}")

    foods = load_foods(sys.argv[1])
    result = []
    for name in ingredients:
        if name in LABELS:
            source_id, source_name, *values = LABELS[name]
            source = "OPEN_FOOD_FACTS"
            # Etykiety ich nie podają.
            micros = {}
        elif name in FREEZE_DRIED:
            food = foods[FREEZE_DRIED[name]]
            source, source_id = "USDA", str(food["fdcId"])
            source_name = food["description"] + " (przeliczone na liofilizowane)"
            values = freeze_dried(from_usda(food), food)
            # Nie wiemy, ile witamin przetrwa suszenie.
            micros = {}
        else:
            food = foods[USDA[name]]
            source, source_id, source_name = "USDA", str(food["fdcId"]), food["description"]
            values = from_usda(food)
            micros = micronutrients(food)
        entry = {"ingredient": name}
        keys = ("energyKcal", "protein", "fat", "carbohydrates", "fibre")
        entry.update({key: round(value, 2) for key, value in zip(keys, values)})
        # Przepisy użytkowników mierzą łyżkami także to, czego nie ma w naszych przepisach.
        grams = density(name, foods[USDA[name]]) if name in USDA and (name in liquids or name not in used) else None
        if grams is not None:
            entry["gramsPerMillilitre"] = grams
        entry["micronutrients"] = micros
        entry.update({"source": source, "sourceId": source_id, "sourceName": source_name})
        check(entry)
        result.append(entry)
    lines = ",\n".join("  " + json.dumps(entry, ensure_ascii=False) for entry in result)
    (DATA / "nutrition.json").write_text(f"[\n{lines}\n]\n", encoding="utf8", newline="\n")
    print(f"Zapisano {len(result)} składników")


if __name__ == "__main__":
    main()
