"""Próba przed ADR 0008: jak dobre plany układają proste algorytmy i jak daleko im do optimum.

Uruchomienie z katalogu projektu: python evaluation/planning-sample/run.py (wymaga numpy).
Jeden sklep, przepisy bez powtórzeń, ilości przeliczone na liczbę osób. Resztki to suma niezużytych części
opakowań produktów nietrwałych, np. pół kostki fety i ćwierć litra mleka to 0,75 opakowania.
"""
import itertools
import json
import math
import random
import statistics
import time

import numpy as np

PEOPLE = 2
STORE = "LIDL"
MEALS = ("BREAKFAST", "LUNCH", "DINNER")


def load(path):
    with open(path, encoding="utf8") as file:
        return json.load(file)


recipes = load("evaluation/search/recipes.json")
ingredients = {item["name"]: item for item in load("data/ingredients.json")}
products = {p["ingredient"]: p for p in load("data/products.json") if p["store"] == STORE and not p["durable"]}
columns = {name: index for index, name in enumerate(sorted(products))}


def packages(recipe):
    """Ile opakowań każdego nietrwałego produktu zużywa przepis, np. 0,4."""
    row = np.zeros(len(columns))
    for item in recipe["ingredients"]:
        product = products.get(item["name"])
        if product:
            amount = item["amount"] * PEOPLE / recipe["servings"]
            if item["unit"] != product["packageUnit"]:
                assert (item["unit"], product["packageUnit"]) == ("PIECE", "GRAM"), item
                amount *= ingredients[item["name"]]["gramsPerPiece"]
            row[columns[item["name"]]] += amount / product["packageAmount"]
    return row


USE = np.array([packages(recipe) for recipe in recipes])


def waste(rows):
    """Resztki dla sumy zużycia, w opakowaniach. Epsilon chroni przed kupnem opakowania przez błąd zaokrąglenia."""
    return (np.ceil(rows - 1e-9) - rows).sum(axis=-1)


def plan_waste(plan):
    return float(waste(USE[plan].sum(axis=0)))


def random_plan(slots, rng):
    plan = []
    for options in slots:
        plan.append(rng.choice([r for r in options if r not in plan]))
    return plan


def greedy_plan(slots):
    """Po kolei wybiera przepis, po którym zostaje najmniej resztek."""
    plan, used = [], np.zeros(len(columns))
    for options in slots:
        best = min((r for r in options if r not in plan), key=lambda r: float(waste(used + USE[r])))
        plan.append(best)
        used += USE[best]
    return plan


def improve(plan, slots):
    """Wymienia jeden przepis na najlepszy inny, dopóki to zmniejsza resztki."""
    plan = list(plan)
    current = plan_waste(plan)
    while True:
        best = (current - 1e-9, None, None)
        total = USE[plan].sum(axis=0)
        for position, options in enumerate(slots):
            allowed = [r for r in options if r not in plan]
            values = waste(total - USE[plan[position]] + USE[allowed])
            index = int(values.argmin())
            if values[index] < best[0]:
                best = (float(values[index]), position, allowed[index])
        if best[1] is None:
            return plan
        current = best[0]
        plan[best[1]] = best[2]


def local_search(slots, starts, seed):
    rng = random.Random(seed)
    plans = [improve(greedy_plan(slots), slots)]
    plans += [improve(random_plan(slots, rng), slots) for _ in range(starts - 1)]
    return min(plans, key=plan_waste)


def optimum(by_meal, days):
    """Sprawdza wszystkie plany. Kolejność dni nie zmienia zakupów, więc wystarczą zbiory przepisów."""
    groups = [np.array(list(itertools.combinations(options, days))) for options in by_meal if options]
    last = groups[-1]
    best = math.inf
    for chosen in itertools.product(*groups[:-1]):
        taken = [int(r) for group in chosen for r in group]
        if len(set(taken)) < len(taken):
            continue
        allowed = last[~np.isin(last, taken).any(axis=1)]
        rows = USE[allowed].sum(axis=1) + USE[taken].sum(axis=0)
        best = min(best, float(waste(rows).min()))
    return best


def candidates(meals, allowed):
    return [[i for i, r in enumerate(recipes) if m in r["mealTypes"] and allowed(r)] if m in meals else [] for m in MEALS]


def vegetarian(recipe):
    return not any({"MEAT", "FISH", "SEAFOOD"} & set(ingredients.get(i["name"], {}).get("foodGroups", []))
                   for i in recipe["ingredients"])


def main():
    everything = lambda recipe: True
    scenarios = [
        ("1 dzień, 3 posiłki", 1, MEALS, everything, True),
        ("4 dni, same obiady", 4, ("LUNCH",), everything, True),
        ("2 dni, 3 posiłki, wegetariańskie", 2, MEALS, vegetarian, True),
        ("3 dni, 3 posiłki", 3, MEALS, everything, False),
        ("3 dni, 3 posiłki, wegetariańskie", 3, MEALS, vegetarian, False),
        ("7 dni, 3 posiłki", 7, MEALS, everything, False),
    ]
    print("| Plan | Losowy | Zachłanny | Lokalne, 1 start | Lokalne, 30 startów | Lokalne, 1000 startów | Optimum | Czas 1000 startów |")
    print("|---|---|---|---|---|---|---|---|")
    for name, days, meals, allowed, exact in scenarios:
        by_meal = candidates(meals, allowed)
        slots = [options for _ in range(days) for options in by_meal if options]
        rng = random.Random(1)
        average = statistics.mean(plan_waste(random_plan(slots, rng)) for _ in range(200))
        greedy = plan_waste(greedy_plan(slots))
        single = plan_waste(local_search(slots, 1, 1))
        few = [plan_waste(local_search(slots, 30, seed)) for seed in range(5)]
        start = time.perf_counter()
        many = [plan_waste(local_search(slots, 1000, seed)) for seed in range(3)]
        seconds = (time.perf_counter() - start) / 3
        best = f"{optimum(by_meal, days):.2f}" if exact else "-"
        print(f"| {name} | {average:.2f} | {greedy:.2f} | {single:.2f} | {min(few):.2f}-{max(few):.2f} "
              f"| {min(many):.2f}-{max(many):.2f} | {best} | {seconds:.2f} s |", flush=True)


if __name__ == "__main__":
    main()
