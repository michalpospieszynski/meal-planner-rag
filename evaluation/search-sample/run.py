"""Mała próba wyszukiwania na przepisach z evaluation/search/recipes.json. Nie zastępuje ewaluacji z etapu 3.

Wymaga uruchomionej aplikacji z bazą, w której są tylko te przepisy.
Użycie: python evaluation/search-sample/run.py [adres aplikacji]
"""

import csv
import json
import sys
from pathlib import Path
from urllib.parse import quote
from urllib.request import urlopen

BASE_URL = sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8080"
HERE = Path(__file__).parent


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    recipes = json.loads((HERE / "../search/recipes.json").read_text(encoding="utf-8"))
    keys = {recipe["title"]: recipe["key"] for recipe in recipes}
    with open(HERE / "queries.csv", encoding="utf-8", newline="") as file:
        rows = list(csv.DictReader(file))

    ranks = []
    for row in rows:
        relevant = set(row["relevant"].split("|"))
        with urlopen(f"{BASE_URL}/api/recipes/search?query={quote(row['query'])}") as response:
            found = [keys[match["recipe"]["title"]] for match in json.load(response)]
        rank = next((position for position, key in enumerate(found, 1) if key in relevant), None)
        ranks.append(rank)
        print(f"{rank or '-':>2}  {row['query']}  (pierwszy: {found[0]})")

    print(f"\nZapytania: {len(ranks)}")
    print(f"Pasujący przepis na 1. miejscu: {sum(rank == 1 for rank in ranks)}")
    print(f"Pasujący przepis w pierwszej trójce: {sum(rank is not None and rank <= 3 for rank in ranks)}")
    print(f"MRR@10: {sum(1 / rank for rank in ranks if rank) / len(ranks):.3f}")


if __name__ == "__main__":
    main()
