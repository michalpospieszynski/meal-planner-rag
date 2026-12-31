"""Mierzy plany z działającej aplikacji: ile zostaje resztek i jak dobrze przepisy pasują do zapytania.

Uruchomienie z katalogu projektu: python evaluation/planning/run.py http://127.0.0.1:8080
Dla każdego zapytania z evaluation/search/queries.json, które ma pasujące przepisy, prosi o plan na 3 dni dla 2 osób.
Dopasowanie to suma ocen przepisów z planu podzielona przez najwyższą możliwą (najlepiej ocenione przepisy, bez reguł).
Odsetek resztek to niezużyta część wszystkich kupionych opakowań produktów nietrwałych.
Ostatnia linia to wyniki poszczególnych zapytań w JSON, do porównania wariantów.
"""
import json
import statistics
import sys
import urllib.error
import urllib.request

DAYS = 3
PEOPLE = 2
MEALS = ["BREAKFAST", "LUNCH", "DINNER"]


def load(path):
    with open(path, encoding="utf8") as file:
        return json.load(file)


def ask(url, body):
    """Zwraca plan albo None, gdy nie da się go ułożyć."""
    request = urllib.request.Request(
        url + "/api/plans", json.dumps(body).encode(), {"Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(request, timeout=60) as response:
            return json.load(response)
    except urllib.error.HTTPError as error:
        if error.code == 422:
            return None
        raise RuntimeError(error.read().decode()) from error


def measure(url):
    recipes = load("data/recipes.json")
    keys = {recipe["title"]: recipe["key"] for recipe in recipes}
    types = {recipe["key"]: set(recipe["mealTypes"]) for recipe in recipes}
    results = []
    for query in load("evaluation/search/queries.json"):
        filters = dict(query.get("filter", {}))
        meals = [filters.pop("mealType")] if "mealType" in filters else MEALS
        grades = {key: grade for key, grade in query["grades"].items() if types[key] & set(meals)}
        if not grades:
            continue
        plan = ask(url, {"query": query["query"], "days": DAYS, "people": PEOPLE, "meals": meals, **filters})
        result = {"id": query["id"], "split": query["split"], "type": query["type"], "waste": None, "bought": None, "match": None}
        if plan:
            best = sum(sorted(grades.values(), reverse=True)[:DAYS * len(meals)])
            result["waste"] = plan["wastedPackages"]
            result["bought"] = sum(item["packages"] for item in plan["shoppingList"] if not item["product"]["durable"])
            result["match"] = sum(grades.get(keys[meal["recipe"]["title"]], 0) for meal in plan["meals"]) / best
        results.append(result)
    return results


def main():
    sys.stdout.reconfigure(encoding="utf8")
    results = measure(sys.argv[1].rstrip("/"))
    print("| Zbiór | Plany | Bez planu | Resztki | Odsetek resztek | Dopasowanie |")
    print("|---|---|---|---|---|---|")
    for split in ("dev", "test"):
        chosen = [result for result in results if result["split"] == split]
        planned = [result for result in chosen if result["match"] is not None]
        print(f"| {split} | {len(planned)} | {len(chosen) - len(planned)} "
              f"| {statistics.mean(result['waste'] for result in planned):.2f} "
              f"| {sum(result['waste'] for result in planned) / sum(result['bought'] for result in planned):.1%} "
              f"| {statistics.mean(result['match'] for result in planned):.3f} |")
    print(json.dumps(results))


if __name__ == "__main__":
    main()
