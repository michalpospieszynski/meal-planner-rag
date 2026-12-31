"""Mierzy, jak premia dla własnych dań zmienia plany. Wymaga kopii bazy po own.sql i profilu local-login.

Uruchomienie z katalogu projektu: python evaluation/planning/own.py ADRES [ADRES...]
Każdy adres to aplikacja z inną wylosowaną własnością przepisów, a wynik to średnia z nich.
Premię ustawia argument aplikacji --mealplanner.planning.own-bonus=1.
"""
import statistics
import sys
import urllib.parse
from concurrent.futures import ThreadPoolExecutor

from ratings import call
from run import load, measure


def own_titles(url):
    """Własne przepisy, które zwraca wyszukiwanie dla zapytań testowych. Inne i tak nie trafią do planu."""
    titles = set()
    for query in load("evaluation/search/queries.json"):
        path = "/api/recipes/search?" + urllib.parse.urlencode({"query": query["query"], "onlyOwnRecipes": "true"})
        titles |= {match["recipe"]["title"] for match in call(url, "GET", path)}
    return titles


def main(urls):
    sys.stdout.reconfigure(encoding="utf8")
    with ThreadPoolExecutor() as pool:
        runs = list(pool.map(lambda url: (own_titles(url), measure(url, [])), urls))
    if any(not own for own, _ in runs):
        sys.exit("Użytkownik nie ma własnych przepisów. Czy own.sql wykonało się na tej bazie?")
    print("| Zbiór | Własne dania w planach | Resztki | Dopasowanie | Różne dania | Naruszenia zasad |")
    print("|---|---|---|---|---|---|")
    for split in ("dev", "test"):
        dishes, plans, variety = [], [], []
        for own, results in runs:
            planned = [result for result in results if result["split"] == split and result["match"] is not None]
            titles = [title for plan in planned for title in plan["titles"]]
            dishes += [title in own for title in titles]
            variety.append(len(set(titles)))
            plans += planned
        print(f"| {split} | {statistics.mean(dishes):.1%} | {statistics.mean(plan['waste'] for plan in plans):.2f} "
              f"| {statistics.mean(plan['match'] for plan in plans):.3f} | {statistics.mean(variety):.0f} "
              f"| {sum(plan['violations'] + plan['repeated'] + plan['split_shopping'] for plan in plans)} |")


if __name__ == "__main__":
    main([url.rstrip("/") for url in sys.argv[1:]])
