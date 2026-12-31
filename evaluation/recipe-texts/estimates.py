"""Mierzy, jak trafnie model szacuje czas i porcje, gdy przepis ich nie podaje.

Z data/recipes.json robi teksty bez czasu i porcji, a szacunki porównuje z prawdziwymi wartościami.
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
    with open("data/recipes.json", encoding="utf8") as file:
        recipes = json.load(file)[:int(sys.argv[2]) if len(sys.argv) > 2 else None]

    def draft(recipe):
        items = "\n".join(f"- {item['amount']} {UNITS[item['unit']]} {item['name']}" for item in recipe["ingredients"])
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


if __name__ == "__main__":
    main()
