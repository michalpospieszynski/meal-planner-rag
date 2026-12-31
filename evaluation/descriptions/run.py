"""Mierzy opisy planów z działającej aplikacji: ile przechodzi kontrolę w kodzie i ile to trwa.

Uruchomienie z katalogu projektu: python evaluation/descriptions/run.py http://127.0.0.1:8080
Dla każdego zapytania z części dev układa plan na 3 dni dla 2 osób i prosi o jego opis.
Wypisuje też opisy, bo kod nie ocenia stylu ani sensu zdań: to trzeba przeczytać.
"""
import json
import statistics
import sys
import time
import urllib.request

# Aplikacja musi działać z profilem local-login. Serwer porównuje token z ciasteczka z tokenem z nagłówka.
HEADERS = {"Content-Type": "application/json", "Cookie": "XSRF-TOKEN=pomiar", "X-XSRF-TOKEN": "pomiar"}


def post(url, body):
    request = urllib.request.Request(url, json.dumps(body).encode(), HEADERS)
    with urllib.request.urlopen(request, timeout=120) as response:
        return json.load(response)


def main():
    sys.stdout.reconfigure(encoding="utf8")
    address = sys.argv[1].rstrip("/")
    with open("evaluation/search/queries.json", encoding="utf8") as file:
        queries = [query for query in json.load(file) if query["split"] == "dev" and any(query["grades"].values())]
    attempts, times = [], []
    for query in queries:
        filters = dict(query.get("filter", {}))
        meals = {"meals": [filters.pop("mealType")]} if "mealType" in filters else {}
        plan = post(address + "/api/plans", {"query": query["query"], "days": 3, "people": 2, **meals, **filters})
        body = {"meals": [{"day": meal["day"], "type": meal["type"], "recipeId": meal["recipe"]["id"]}
                          for meal in plan["meals"]]}
        start = time.perf_counter()
        description = post(address + "/api/plan-descriptions", body)
        times.append(time.perf_counter() - start)
        attempts.append(description["attempts"] if description["sentences"] else None)
        print(f"{query['id']} [{attempts[-1] or 'brak opisu'}]",
              " ".join(sentence["text"] for sentence in description["sentences"]))
    print(f"\n{len(attempts)} planów: opis za pierwszym razem {attempts.count(1)}, za drugim {attempts.count(2)}, "
          f"bez opisu {attempts.count(None)}")
    print(f"czas: mediana {statistics.median(times):.1f} s, najdłużej {max(times):.1f} s")


if __name__ == "__main__":
    main()
