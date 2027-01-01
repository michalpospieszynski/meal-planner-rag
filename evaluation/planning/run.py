"""Mierzy plany z działającej aplikacji: ile zostaje resztek i jak dobrze przepisy pasują do zapytania.

Uruchomienie z katalogu projektu: python evaluation/planning/run.py http://127.0.0.1:8080
Dla każdego zapytania z evaluation/search/queries.json, które ma pasujące przepisy, prosi o plan na 3 dni dla 2 osób.
Inną liczbę dni ustawia opcja --days=7.
Dopasowanie to suma ocen przepisów z planu podzielona przez najwyższą możliwą (najlepiej ocenione przepisy, bez reguł).
Odsetek resztek to niezużyta część wszystkich kupionych opakowań produktów nietrwałych.
Kolejne argumenty, np. 1700 2500, to cele w kcal obu osób; jeden dotyczy każdej. Skrypt wypisuje, jak blisko nich są
dni planów całodziennych. Opcja --snack dodaje do nich przekąskę.
Kolumna "Dania ze składnikiem spoza katalogu" ma sens po usunięciu części produktów poleceniem z missing.sql.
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
DIETS = {"VEGETARIAN": ["MEAT", "FISH", "SEAFOOD"],
         "VEGAN": ["MEAT", "FISH", "SEAFOOD", "DAIRY", "CHEESE", "EGGS", "HONEY"]}

# Aplikacja musi działać z profilem local-login. Serwer porównuje token z ciasteczka z tokenem z nagłówka.
HEADERS = {"Content-Type": "application/json", "Cookie": "XSRF-TOKEN=pomiar", "X-XSRF-TOKEN": "pomiar"}


def load(path):
    with open(path, encoding="utf8") as file:
        return json.load(file)


def ask(url, body):
    """Zwraca plan albo None, gdy nie da się go ułożyć."""
    request = urllib.request.Request(
        url + "/api/plans", json.dumps(body).encode(), HEADERS)
    try:
        with urllib.request.urlopen(request, timeout=60) as response:
            return json.load(response)
    except urllib.error.HTTPError as error:
        if error.code == 422:
            return None
        raise RuntimeError(error.read().decode()) from error


def violations(plan, meals, filters, recipes, ingredients):
    """Liczy naruszenia twardych ograniczeń na podstawie plików z danymi, a nie odpowiedzi aplikacji."""
    groups = set(filters.get("withoutGroups", [])) | set(DIETS.get(filters.get("diet"), []))
    count = 0
    for meal in plan["meals"]:
        recipe = recipes[meal["recipe"]["title"]]
        count += meal["type"] not in recipe["mealTypes"] or meal["type"] not in meals
        count += recipe["totalTimeMinutes"] > filters.get("maxTimeMinutes", 10_000)
        for item in recipe["ingredients"]:
            details = ingredients[item["name"]]
            count += bool(set(details["allergens"]) & set(filters.get("withoutAllergens", [])))
            count += bool(set(details["foodGroups"]) & groups)
            count += item["name"] in filters.get("withoutIngredients", [])
            possible = set(details.get("possibleAllergens", [])) & set(filters.get("withoutAllergens", []))
            count += bool(possible) and not meal["warnings"]
    return count


def measure(url, targets):
    recipes = load("data/recipes.json")
    keys = {recipe["title"]: recipe["key"] for recipe in recipes}
    types = {recipe["key"]: set(recipe["mealTypes"]) for recipe in recipes}
    by_title = {recipe["title"]: recipe for recipe in recipes}
    ingredients = {item["name"]: item for item in load("data/ingredients.json")}
    results = []
    for query in load("evaluation/search/queries.json"):
        filters = dict(query.get("filter", {}))
        meals = [filters.pop("mealType")] if "mealType" in filters else MEALS
        grades = {key: grade for key, grade in query["grades"].items() if types[key] & set(meals)}
        if not grades:
            continue
        plan = ask(url, {"query": query["query"], "days": DAYS, "people": PEOPLE, "meals": meals, **filters,
                         "targets": [{"energyKcal": energy} for energy in targets]})
        result = {"id": query["id"], "split": query["split"], "type": query["type"], "waste": None, "bought": None, "match": None}
        if plan:
            best = sum(sorted(grades.values(), reverse=True)[:DAYS * len(meals)])
            result["violations"] = violations(plan, meals, filters, by_title, ingredients)
            result["split_shopping"] = plan["secondStore"] is not None
            result["repeated"] = len(plan["meals"]) - len({meal["recipe"]["id"] for meal in plan["meals"]})
            result["repeated_ingredients"] = plan.get("repeatedIngredients", [])
            if len(meals) == len(MEALS):
                # Dzień z daniem o nieznanych wartościach odżywczych ma tu None.
                result["days"] = [day["people"] for day in plan["nutrition"]]
            result["waste"] = plan["wastedPackages"]
            elsewhere = {item["ingredient"] for item in plan["buyElsewhere"]}
            result["elsewhere"] = [any(item["name"] in elsewhere for item in meal["recipe"]["ingredients"]) for meal in plan["meals"]]
            result["titles"] = [meal["recipe"]["title"] for meal in plan["meals"]]
            result["bought"] = sum(item["packages"] for item in plan["shoppingList"] if not item["product"]["durable"])
            result["match"] = sum(grades.get(keys[meal["recipe"]["title"]], 0) for meal in plan["meals"]) / best
        results.append(result)
    return results


def print_days(results, person, energy):
    """Minimum białka i błonnika jest takie jak domyślne w aplikacji."""
    protein, fibre = energy * 50 / 2000, 25
    print(f"\nOsoba {person + 1}, cel {energy} kcal")
    print("| Zbiór | Dni | Mediana kcal | Średnie odchylenie energii | Dni w granicach 10% energii "
          "| Dni z minimum białka | Dni z minimum błonnika |")
    print("|---|---|---|---|---|---|---|")
    for split in ("dev", "test"):
        days = [day[person] for result in results if result["split"] == split for day in result.get("days", [])
                if day is not None]
        errors = [abs(day["energyKcal"] / energy - 1) for day in days]
        print(f"| {split} | {len(days)} | {statistics.median(day['energyKcal'] for day in days):.0f} "
              f"| {statistics.mean(errors):.1%} | {statistics.mean(error <= 0.1 for error in errors):.0%} "
              f"| {statistics.mean(day['protein'] >= protein for day in days):.0%} "
              f"| {statistics.mean(day['fibre'] >= fibre for day in days):.0%} |")


def main():
    global DAYS
    for option in [argument for argument in sys.argv if argument.startswith("--days=")]:
        sys.argv.remove(option)
        DAYS = int(option.removeprefix("--days="))
    if "--snack" in sys.argv:
        sys.argv.remove("--snack")
        MEALS.insert(2, "SNACK")
    sys.stdout.reconfigure(encoding="utf8")
    targets = [int(energy) for energy in sys.argv[2:]]
    targets = targets * PEOPLE if len(targets) == 1 else targets
    results = measure(sys.argv[1].rstrip("/"), targets)
    print("| Zbiór | Plany | Bez planu | Resztki | Odsetek resztek | Dopasowanie "
          "| Dania ze składnikiem spoza katalogu |")
    print("|---|---|---|---|---|---|---|")
    for split in ("dev", "test"):
        chosen = [result for result in results if result["split"] == split]
        planned = [result for result in chosen if result["match"] is not None]
        print(f"| {split} | {len(planned)} | {len(chosen) - len(planned)} "
              f"| {statistics.mean(result['waste'] for result in planned):.2f} "
              f"| {sum(result['waste'] for result in planned) / sum(result['bought'] for result in planned):.1%} "
              f"| {statistics.mean(result['match'] for result in planned):.3f} "
              f"| {statistics.mean(dish for result in planned for dish in result['elsewhere']):.1%} |")
    planned = [result for result in results if result["match"] is not None]
    print(f"\nNaruszenia ograniczeń: {sum(result['violations'] for result in planned)}, "
          f"plany z dwóch sklepów: {sum(result['split_shopping'] for result in planned)}, "
          f"powtórzone przepisy: {sum(result['repeated'] for result in planned)}, "
          f"plany ze składnikiem ponad regułę: {sum(bool(result['repeated_ingredients']) for result in planned)}")
    for person, energy in enumerate(targets or [2000]):
        print_days(results, person, energy)
    print(json.dumps(results))


if __name__ == "__main__":
    main()
