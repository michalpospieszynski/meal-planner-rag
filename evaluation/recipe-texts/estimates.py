"""Mierzy, jak trafnie model szacuje czas, porcje i ilości, gdy przepis ich nie podaje.

Z evaluation/search/recipes.json robi teksty bez czasu i porcji oraz bez ilości co trzeciego składnika, a szacunki porównuje z prawdziwymi wartościami.
Wymaga działającej aplikacji z profilem local-login. Niczego nie zapisuje w bazie.
Uruchomienie z katalogu projektu: python evaluation/recipe-texts/estimates.py [ADRES] [LICZBA PRZEPISÓW]
"""
import json
import statistics
import sys
from concurrent.futures import ThreadPoolExecutor

from run import ask

UNITS = {"GRAM": "g", "MILLILITRE": "ml", "PIECE": "szt."}


def main():
    sys.stdout.reconfigure(encoding="utf8")
    address = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080"
    with open("evaluation/search/recipes.json", encoding="utf8") as file:
        recipes = json.load(file)[:int(sys.argv[2]) if len(sys.argv) > 2 else None]

    def draft(recipe):
        items = "\n".join(f"- {item['name']}" if index % 3 == 2 else f"- {item['amount']} {UNITS[item['unit']]} {item['name']}"
                          for index, item in enumerate(recipe["ingredients"]))
        text = f"{recipe['title']}\n\nSkładniki:\n{items}\n\nPrzygotowanie:\n{recipe['instructions']}"
        return ask(address, {"text": text, "title": recipe["title"]})[0]

    with ThreadPoolExecutor(4) as pool:
        drafts = list(pool.map(draft, recipes))
    for label, topic, field, limit in (("czas", "TIME", "totalTimeMinutes", 0.35), ("porcje", "SERVINGS", "servings", 0)):
        pairs = [(recipe[field], got[field], recipe["title"]) for recipe, got in zip(recipes, drafts)
                 if topic in got["estimated"]]
        close = [pair for pair in pairs if abs(pair[1] - pair[0]) <= max(limit * pair[0], 10 if topic == "TIME" else 0)]
        print(f"{label}: oszacowane {len(pairs)}/{len(recipes)}, bliskie {len(close)}/{len(pairs)},"
              f" średni błąd {statistics.mean(abs(got - real) for real, got, _ in pairs):.1f},"
              f" za niskie {sum(got < real for real, got, _ in pairs)}, za wysokie {sum(got > real for real, got, _ in pairs)}")
        for real, got, title in sorted(pairs, key=lambda pair: -abs(pair[1] - pair[0]))[:6]:
            print(f"   {title}: {got} zamiast {real}")
        for recipe, got in zip(recipes, drafts):
            if topic not in got["estimated"]:
                print(f"   bez szacunku: {recipe['title']}: {got[field]} zamiast {recipe[field]}")

    pairs, missing = [], 0
    for recipe, got in zip(recipes, drafts):
        found = {item["name"]: item for item in got["ingredients"]}
        for real in recipe["ingredients"][2::3]:
            item = found.get(real["name"])
            if item is None or not item["estimatedByModel"]:
                missing += 1
                print(f"   bez szacunku: {recipe['title']}: {real['name']}: {item and item['text']}")
            else:
                pairs.append((real, item, recipe["title"]))
    same = [pair for pair in pairs if pair[0]["unit"] == pair[1]["unit"]]
    ratio = lambda pair: max(pair[1]["amount"] / pair[0]["amount"], pair[0]["amount"] / pair[1]["amount"])
    print(f"ilości: oszacowane {len(pairs)}/{len(pairs) + missing}, ta sama jednostka {len(same)}/{len(pairs)},"
          f" do 1,5 raza {sum(ratio(pair) <= 1.5 for pair in same)}/{len(same)}, do 2 razy {sum(ratio(pair) <= 2 for pair in same)}/{len(same)}")
    for real, item, title in sorted(same, key=ratio, reverse=True)[:12]:
        print(f"   {title}: {real['name']}: {item['amount']} zamiast {real['amount']} {real['unit']}")
    for real, item, title in [pair for pair in pairs if pair not in same][:12]:
        print(f"   inna jednostka: {real['name']}: {item['amount']} {item['unit']} zamiast {real['amount']} {real['unit']}")


if __name__ == "__main__":
    main()
