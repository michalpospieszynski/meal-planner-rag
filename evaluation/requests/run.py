"""Mierzy, jak aplikacja odczytuje prośbę o plan: model razem ze słownikiem i pytaniami.

Wymaga działającej aplikacji z zaimportowanymi składnikami.
Uruchomienie z katalogu projektu: python evaluation/requests/run.py [ADRES] [PLIK Z PROŚBAMI]
Wykluczenia porównujemy po skutku: które z naszych składników odpadną. Dzięki temu "bez mięsa, ryb i owoców morza"
i dieta wegetariańska to ta sama odpowiedź. Alergen z prośby musi być jednak podany jako alergen, bo tylko wtedy
działają ostrzeżenia o alergenach zależnych od producenta.
"""
import json
import statistics
import sys
import time
import urllib.request

MEALS = ["BREAKFAST", "LUNCH", "DINNER"]
GROUPS = ["MEAT", "FISH", "SEAFOOD", "DAIRY", "CHEESE", "EGGS", "HONEY"]
DIETS = {"VEGETARIAN": ["MEAT", "FISH", "SEAFOOD"], "VEGAN": GROUPS}

# Aplikacja musi działać z profilem local-login. Serwer porównuje token z ciasteczka z tokenem z nagłówka.
HEADERS = {"Content-Type": "application/json", "Cookie": "XSRF-TOKEN=pomiar", "X-XSRF-TOKEN": "pomiar"}


def load(path):
    with open(path, encoding="utf8") as file:
        return json.load(file)


def ask(address, request):
    call = urllib.request.Request(
        f"{address}/api/plan-requests", json.dumps({"text": request}).encode(), HEADERS)
    start = time.perf_counter()
    with urllib.request.urlopen(call, timeout=120) as response:
        answer = json.load(response)
    return answer["request"], answer["questions"], time.perf_counter() - start


def excluded(ingredients, allergens, groups, diet, names):
    """Składniki, które odpadną po takich wykluczeniach."""
    groups = set(groups) | set(DIETS.get(diet, []))
    return {item["name"] for item in ingredients
            if set(item["allergens"]) & set(allergens) or set(item["foodGroups"]) & groups or item["name"] in names}


def check(case, answer, questions, ingredients):
    """Zwraca wynik każdego pola: True, gdy jest poprawne."""
    wanted = excluded(ingredients, case.get("allergens", []), case.get("groups", []), case.get("diet"),
                      case.get("ingredients", []))
    got = excluded(ingredients, answer["withoutAllergens"], answer["withoutGroups"], answer["diet"],
                   answer["withoutIngredients"])
    asked = " ".join(item["text"] for item in questions if item["topic"] in ("EXCLUSIONS", "DIET")).lower()
    complete = wanted <= got and set(case.get("allergens", [])) <= set(answer["withoutAllergens"])
    others = case.get("other", [])
    return {
        "dni": answer["days"] == case["days"],
        "osoby": answer["people"] == case["people"],
        "posiłki": set(answer["meals"]) == set(case.get("meals", MEALS)),
        "czas": answer["maxTimeMinutes"] == case.get("minutes"),
        "na co ma ochotę": all(word in answer["query"].lower() for word in case.get("words", [])),
        "żadne wykluczenie nie zginęło": complete and all(word in asked for word in others),
        "nic zbędnego nie wykluczono": got <= wanted,
        # Nie wchodzą do oceny "wszystko poprawne":
        "* pominięcie widać w pytaniu": complete and not others or bool(asked),
        "* bez zbędnych pytań": not asked or not complete or bool(others),
    }


def main():
    sys.stdout.reconfigure(encoding="utf8")
    address = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080"
    cases = load(sys.argv[2] if len(sys.argv) > 2 else "evaluation/requests/cases.json")
    ingredients = load("data/ingredients.json")
    ask(address, "Obiad na jutro")  # rozgrzewka: ładowanie modelu nie wchodzi do czasu

    results, times = [], []
    for case in cases:
        answer, questions, seconds = ask(address, case["request"])
        times.append(seconds)
        result = check(case, answer, questions, ingredients)
        results.append(result)
        wrong = [field for field, correct in result.items() if not correct]
        if wrong:
            print(f"{case['id']}. {case['request']}\n   {', '.join(wrong)}: {json.dumps(answer, ensure_ascii=False)}")
            print("   pytania:", " ".join(item["text"] for item in questions))
    print(f"\n{len(cases)} próśb")
    for field in results[0]:
        print(f"  {field}: {sum(result[field] for result in results)}/{len(cases)}")
    correct = sum(all(value for field, value in result.items() if not field.startswith("*")) for result in results)
    print(f"  wszystko poprawne: {correct}/{len(cases)}")
    print(f"  czas: mediana {statistics.median(times):.2f} s, najdłużej {max(times):.2f} s")


if __name__ == "__main__":
    main()
