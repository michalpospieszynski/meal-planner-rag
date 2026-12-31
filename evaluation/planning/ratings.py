"""Mierzy, jak oceny dań zmieniają plany.

Uruchomienie z katalogu projektu: python evaluation/planning/ratings.py http://127.0.0.1:8080
Aplikacja musi działać z profilem local-login, a użytkownik testowy nie może mieć własnych ocen: skrypt je zapisuje i usuwa.
Trzy wymyślone osoby lubią po 15% przepisów i nie lubią innych 15%, wylosowanych ze stałym ziarnem.
Plany są takie jak w run.py. Wiersz "bez ocen" liczy te same dania w planach, które ocen nie znają.
"""
import json
import random
import statistics
import sys
import urllib.parse
import urllib.request

from run import HEADERS, load, measure

RATERS = 3
SHARE = 0.15


def call(url, method, path, body=None):
    data = None if body is None else json.dumps(body).encode()
    with urllib.request.urlopen(urllib.request.Request(url + path, data, HEADERS, method=method), timeout=60) as response:
        text = response.read()
        return json.loads(text) if text else None


def find_recipes(url):
    """Przepisy, które zwraca wyszukiwanie dla zapytań testowych. Inne i tak nie trafią do planu."""
    found = {}
    for query in load("evaluation/search/queries.json"):
        path = "/api/recipes/search?" + urllib.parse.urlencode({"query": query["query"]})
        found.update({match["recipe"]["title"]: match["recipe"]["id"] for match in call(url, "GET", path)})
    return found


def measure_rated(url, recipes, liked, disliked):
    try:
        for title in liked | disliked:
            call(url, "PUT", f"/api/ratings/{recipes[title]}", {"liked": title in liked})
        return measure(url, [])
    finally:
        for title in liked | disliked:
            call(url, "DELETE", f"/api/ratings/{recipes[title]}")


def describe(label, split, runs):
    """`runs` to trójki: wyniki, lubiane i nielubiane dania jednej osoby."""
    dishes, plans, variety = [], [], []
    for results, liked, disliked in runs:
        planned = [result for result in results if result["split"] == split and result["waste"] is not None]
        titles = [title for plan in planned for title in plan["titles"]]
        dishes += [(title in liked, title in disliked) for title in titles]
        variety.append(len(set(titles)))
        plans += planned
    print(f"| {split} | {label} | {statistics.mean(liked for liked, _ in dishes):.1%} "
          f"| {statistics.mean(disliked for _, disliked in dishes):.1%} "
          f"| {statistics.mean(plan['waste'] for plan in plans):.2f} "
          f"| {statistics.mean(plan['match'] for plan in plans):.3f} | {statistics.mean(variety):.0f} "
          f"| {sum(plan['violations'] + plan['repeated'] + plan['split_shopping'] for plan in plans)} |")


def main(url):
    sys.stdout.reconfigure(encoding="utf8")
    if call(url, "GET", "/api/ratings"):
        sys.exit("Użytkownik testowy ma już oceny. Uruchom pomiar na osobnej bazie.")
    recipes = find_recipes(url)
    unrated = measure(url, [])
    before, after = [], []
    for rater in range(RATERS):
        titles = sorted(recipes)
        random.Random(rater).shuffle(titles)
        size = round(len(titles) * SHARE)
        liked, disliked = set(titles[:size]), set(titles[size:2 * size])
        before.append((unrated, liked, disliked))
        after.append((measure_rated(url, recipes, liked, disliked), liked, disliked))
    print("| Zbiór | Plany | Dania lubiane | Dania nielubiane | Resztki | Dopasowanie | Różne dania | Naruszenia zasad |")
    print("|---|---|---|---|---|---|---|---|")
    for split in ("dev", "test"):
        describe("bez ocen", split, before)
        describe("z ocenami", split, after)


if __name__ == "__main__":
    main(sys.argv[1].rstrip("/"))
