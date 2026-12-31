"""Mierzy, jak aplikacja odczytuje przepis z tekstu: model razem z kontrolą braków w kodzie.

Wymaga działającej aplikacji z profilem local-login i zaimportowanymi składnikami. Niczego nie zapisuje w bazie.
Uruchomienie z katalogu projektu: python evaluation/recipe-texts/run.py [ADRES] [dev|test] [PLIK]
cases.json to teksty, a links.json to adresy prawdziwych stron. Treści stron nie zapisujemy, więc mogą się zmienić.
Zdjęcia i skany robi make_files.py, a ich lista to target/recipe-files/files.json.
W cases.json null to brak, który trzeba wykryć, a pole z dopiskiem Optional podaje drugą dopuszczalną odpowiedź.
"""
import json
import re
import statistics
import sys
import time
import unicodedata
import urllib.request

HEADERS = {"Content-Type": "application/json", "Cookie": "XSRF-TOKEN=pomiar", "X-XSRF-TOKEN": "pomiar"}


def ask(address, case):
    headers = HEADERS
    if "file" in case:
        with open(case["file"], "rb") as file:
            path, data = "/from-file", (b'--granica\r\nContent-Disposition: form-data; name="file"; filename="przepis"\r\n\r\n'
                                        + file.read() + b"\r\n--granica--\r\n")
        headers = HEADERS | {"Content-Type": "multipart/form-data; boundary=granica"}
    elif "url" in case:
        path, data = "/from-link", json.dumps({"url": case["url"]}).encode()
    else:
        path, data = "", json.dumps({"text": case["text"]}).encode()
    call = urllib.request.Request(f"{address}/api/recipe-drafts{path}", data, headers)
    start = time.perf_counter()
    with urllib.request.urlopen(call, timeout=180) as response:
        answer = json.load(response)
    # Z pliku może powstać kilka przepisów.
    drafts = answer if isinstance(answer, list) else [answer]
    chosen = next((draft for draft in drafts if draft["title"] and similar(case["title"], draft["title"])), drafts[0])
    return chosen, time.perf_counter() - start


def words(text):
    plain = unicodedata.normalize("NFD", (text or "").lower().replace("ł", "l"))
    return re.findall(r"[a-z0-9]+", "".join(char for char in plain if not unicodedata.combining(char)))


def similar(wanted, got):
    """Każde słowo oczekiwanej nazwy ma odpowiednik z tym samym początkiem, więc odmiana nie przeszkadza."""
    return any(all(any(word[:4] == other[:4] for other in words(got)) for word in words(name))
               for name in wanted.split("|"))


def pair(wanted, got):
    """Łączy składniki od najdokładniejszych nazw, żeby "papryka" nie zajęła miejsca "papryka wędzona"."""
    left, pairs = list(got), {}
    for index in sorted(range(len(wanted)), key=lambda i: -len(words(wanted[i][0].split("|")[0]))):
        matching = [item for item in left if similar(wanted[index][0], item["name"])]
        if matching:
            pairs[index] = min(matching, key=lambda item: len(words(item["name"])))
            left.remove(pairs[index])
    return pairs, left


def main():
    sys.stdout.reconfigure(encoding="utf8")
    address = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080"
    path = sys.argv[3] if len(sys.argv) > 3 else "evaluation/recipe-texts/cases.json"
    with open(path, encoding="utf8") as file:
        cases = [case for case in json.load(file) if len(sys.argv) < 3 or case["split"] == sys.argv[2]]

    count = dict.fromkeys(["składniki", "znalezione", "ilości", "zbędne", "podane", "odczytane", "braki", "wykryte",
                           "oszacowane", "zmyślone", "błędne", "tytuły", "pytania o przygotowanie", "pytania o pominięte"], 0)
    times = []

    def value(label, wanted, got, optional, notes, estimated=False):
        """Jedna wartość: podana w tekście albo brak, który trzeba wykryć. Oznaczony szacunek to wykryty brak."""
        if wanted is None and estimated:
            count["oszacowane"] += 1
            notes.append(f"oszacowane {label}: {got}")
            got = None
        if wanted is None:
            count["braki"] += 1
            count["wykryte"] += got is None
            if got is not None and got != optional:
                count["zmyślone"] += 1
                notes.append(f"zmyślone {label}: {got}")
            elif got is not None:
                notes.append(f"dopuszczalne {label}: {got}")
        else:
            count["podane"] += 1
            count["odczytane"] += got == wanted
            if got != wanted:
                count["błędne"] += got is not None
                notes.append(f"{label}: {got} zamiast {wanted}")
        return got == wanted

    for case in cases:
        draft, seconds = ask(address, case)
        times.append(seconds)
        notes = []
        title = similar(case["title"], draft["title"]) or case.get("titleOptional") and draft["title"] is None
        count["tytuły"] += bool(title)
        if not title:
            notes.append(f"tytuł: {draft['title']}")
        value("czas", case["minutes"], draft["totalTimeMinutes"], case.get("minutesOptional"), notes, "TIME" in draft.get("estimated", []))
        value("porcje", case["servings"], draft["servings"], case.get("servingsOptional"), notes, "SERVINGS" in draft.get("estimated", []))
        pairs, extra = pair(case["ingredients"], draft["ingredients"])
        for index, (name, amount, unit) in enumerate(case["ingredients"]):
            count["składniki"] += 1
            if index not in pairs:
                notes.append(f"brak składnika: {name}")
                count["podane" if amount is not None else "braki"] += 1
                continue
            count["znalezione"] += 1
            item = pairs[index]
            got = None if item["amount"] is None else (float(item["amount"]), item["unit"])
            count["ilości"] += value(name, None if amount is None else (float(amount), unit), got, None, notes,
                                     item.get("estimatedByModel", False))
        # Ten sam składnik w dwóch częściach przepisu, np. sól w cieście i w sosie, nie jest zbędny.
        extra = [item for item in extra if not any(similar(name, item["name"]) for name, _, _ in case["ingredients"])]
        count["zbędne"] += len(extra)
        notes += [f"zbędny składnik: {item['name']}" for item in extra]
        for question in draft["questions"]:
            missed = question["text"].startswith("Czy potrzebny")
            count["pytania o pominięte"] += missed
            count["pytania o przygotowanie"] += question["topic"] == "INSTRUCTIONS"
            if missed or question["topic"] == "INSTRUCTIONS":
                notes.append(f"pytanie: {question['text']}")
        if notes:
            print(f"{case['id']}. {case['title']}" + (f" ({case['kind']})" if "kind" in case else ""))
            for note in notes:
                print(f"   {note}")

    print(f"\n{len(cases)} przepisów")
    print(f"  tytuł: {count['tytuły']}/{len(cases)}")
    print(f"  znalezione składniki: {count['znalezione']}/{count['składniki']}, zbędne: {count['zbędne']}")
    print(f"  składnik z poprawną ilością i jednostką albo z wykrytym brakiem: {count['ilości']}/{count['składniki']}")
    print(f"  wartości podane w tekście odczytane poprawnie: {count['odczytane']}/{count['podane']},"
          f" błędne: {count['błędne']}")
    print(f"  wykryte braki: {count['wykryte']}/{count['braki']}, zmyślone wartości: {count['zmyślone']},"
          f" oznaczone szacunki: {count['oszacowane']}")
    print(f"  pytania o pominięty składnik: {count['pytania o pominięte']},"
          f" o przygotowanie: {count['pytania o przygotowanie']}")
    print(f"  czas: mediana {statistics.median(times):.1f} s, najdłużej {max(times):.1f} s")


if __name__ == "__main__":
    main()
