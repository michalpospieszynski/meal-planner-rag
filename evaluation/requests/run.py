"""Mierzy, jak model przez Ollamę odczytuje prośbę o plan posiłków.

Uruchomienie z katalogu projektu: python evaluation/requests/run.py MODEL [--cpu] [--limit N]
Wykluczenia porównujemy po skutku: które z naszych składników odpadną. Dzięki temu "bez mięsa, ryb i owoców morza"
i dieta wegetariańska to ta sama odpowiedź. Alergen z prośby musi być jednak podany jako alergen, bo tylko wtedy
działają ostrzeżenia o alergenach zależnych od producenta.
"""
import argparse
import json
import statistics
import sys
import time
import urllib.request

MEALS = ["BREAKFAST", "LUNCH", "DINNER"]
ALLERGENS = ["GLUTEN", "CRUSTACEANS", "EGGS", "FISH", "PEANUTS", "SOYBEANS", "MILK", "NUTS", "CELERY", "MUSTARD",
             "SESAME", "SULPHITES", "LUPIN", "MOLLUSCS"]
GROUPS = ["MEAT", "FISH", "SEAFOOD", "DAIRY", "CHEESE", "EGGS", "HONEY"]
DIETS = {"VEGETARIAN": ["MEAT", "FISH", "SEAFOOD"], "VEGAN": GROUPS}

PROMPT = """Odczytaj prośbę o plan posiłków i zapisz ją w polach. Nie zgaduj: zapisz tylko to, co wynika z prośby.

- query: krótko, na jakie dania użytkownik ma ochotę, bez liczby dni, osób i bez wykluczeń; pusty tekst, gdy nie podał
- days: liczba dni; dziś, jutro albo jeden konkretny dzień to 1, weekend to 2, tydzień to 7; null, gdy nie podał
- people: liczba osób, razem z piszącym, jeśli też będzie jadł; null, gdy nie podał
- meals: BREAKFAST to śniadanie, LUNCH to obiad, DINNER to kolacja; gdy nie wskazał posiłków, wszystkie trzy
- maxTimeMinutes: najdłuższy czas przygotowania w minutach, tylko gdy podał konkretny czas; w przeciwnym razie null
- diet: VEGETARIAN lub VEGAN, w przeciwnym razie null
- withoutAllergens: alergeny do wykluczenia. GLUTEN: gluten, CRUSTACEANS: skorupiaki, EGGS: jaja, FISH: ryby,
  PEANUTS: orzeszki ziemne, SOYBEANS: soja, MILK: mleko, NUTS: orzechy, CELERY: seler, MUSTARD: gorczyca,
  SESAME: sezam, SULPHITES: siarczyny, LUPIN: łubin, MOLLUSCS: mięczaki
- withoutGroups: grupy do wykluczenia. MEAT: mięso, FISH: ryby, SEAFOOD: owoce morza, DAIRY: nabiał, CHEESE: sery,
  EGGS: jajka, HONEY: miód
- withoutIngredients: pojedyncze składniki do wykluczenia, nazwami z dozwolonej listy
- otherExclusions: wykluczenia, których nie da się zapisać w żadnym z powyższych pól, słowami użytkownika

Prośba: {request}"""


def load(path):
    with open(path, encoding="utf8") as file:
        return json.load(file)


def schema(names):
    def many(values):
        return {"type": "array", "items": {"type": "string", "enum": values}}

    number = {"type": ["integer", "null"]}
    fields = {
        "query": {"type": "string"}, "days": number, "people": number, "meals": many(MEALS), "maxTimeMinutes": number,
        "diet": {"type": ["string", "null"], "enum": [*DIETS, None]}, "withoutAllergens": many(ALLERGENS),
        "withoutGroups": many(GROUPS), "withoutIngredients": many(names),
        "otherExclusions": {"type": "array", "items": {"type": "string"}},
    }
    return {"type": "object", "properties": fields, "required": list(fields)}


def ask(model, request, names, cpu):
    body = {
        "model": model, "messages": [{"role": "user", "content": PROMPT.format(request=request)}],
        "format": schema(names), "stream": False, "think": False,
        "options": {"temperature": 0, "seed": 1, "num_predict": 500} | ({"num_gpu": 0} if cpu else {}),
    }
    call = urllib.request.Request(
        "http://127.0.0.1:11434/api/chat", json.dumps(body).encode(), {"Content-Type": "application/json"})
    start = time.perf_counter()
    with urllib.request.urlopen(call, timeout=300) as response:
        content = json.load(response)["message"]["content"]
    seconds = time.perf_counter() - start
    try:
        return json.loads(content), seconds
    except json.JSONDecodeError:
        return None, seconds


def excluded(ingredients, allergens, groups, diet, names):
    """Składniki, które odpadną po takich wykluczeniach."""
    groups = set(groups) | set(DIETS.get(diet, []))
    return {item["name"] for item in ingredients
            if set(item["allergens"]) & set(allergens) or set(item["foodGroups"]) & groups or item["name"] in names}


def check(case, answer, ingredients):
    """Zwraca wynik każdego pola: True, gdy jest poprawne."""
    wanted = excluded(ingredients, case.get("allergens", []), case.get("groups", []), case.get("diet"),
                      case.get("ingredients", []))
    got = excluded(ingredients, answer["withoutAllergens"], answer["withoutGroups"], answer["diet"],
                   answer["withoutIngredients"])
    others = " ".join(answer["otherExclusions"]).lower()
    query = answer["query"].lower()
    return {
        "days": answer["days"] == case["days"],
        "people": answer["people"] == case["people"],
        "meals": set(answer["meals"]) == set(case.get("meals", MEALS)),
        "time": answer["maxTimeMinutes"] == case.get("minutes"),
        "query": all(word in query for word in case.get("words", [])),
        "nothing missed": wanted <= got and set(case.get("allergens", [])) <= set(answer["withoutAllergens"])
                          and all(word in others for word in case.get("other", [])),
        "nothing extra": got <= wanted,
    }


def main():
    sys.stdout.reconfigure(encoding="utf8")
    parser = argparse.ArgumentParser()
    parser.add_argument("model")
    parser.add_argument("--cpu", action="store_true", help="bez karty graficznej")
    parser.add_argument("--limit", type=int, help="tylko pierwsze N próśb, do pomiaru czasu")
    args = parser.parse_args()

    ingredients = load("data/ingredients.json")
    names = [item["name"] for item in ingredients]
    cases = load("evaluation/requests/cases.json")[:args.limit]
    ask(args.model, "Obiad na jutro", names, args.cpu)  # rozgrzewka: ładowanie modelu nie wchodzi do czasu

    results, times = [], []
    for case in cases:
        answer, seconds = ask(args.model, case["request"], names, args.cpu)
        times.append(seconds)
        result = check(case, answer, ingredients) if answer else None
        results.append(result)
        wrong = [field for field, correct in result.items() if not correct] if result else ["brak odpowiedzi"]
        if wrong:
            print(f"{case['id']}. {case['request']}\n   {', '.join(wrong)}: {json.dumps(answer, ensure_ascii=False)}")
    answered = [result for result in results if result]
    print(f"\n{args.model}{' (CPU)' if args.cpu else ''}: {len(cases)} próśb, bez odpowiedzi {len(cases) - len(answered)}")
    for field in answered[0]:
        print(f"  {field}: {sum(result[field] for result in answered)}/{len(cases)}")
    print(f"  wszystko poprawne: {sum(all(result.values()) for result in answered)}/{len(cases)}")
    print(f"  czas: mediana {statistics.median(times):.2f} s, najdłużej {max(times):.2f} s")


if __name__ == "__main__":
    main()
