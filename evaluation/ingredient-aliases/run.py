"""Mierzy, czy model językowy rozpoznaje odmiany nazw składników. Wymaga działającej Ollamy.

Użycie: python run.py MODEL [--cpu] [--limit N]
"""
import argparse
import csv
import json
import pathlib
import statistics
import sys
import time
import urllib.request

NEW = "NOWY"
PROMPT = """Porządkujesz listę składników kuchennych. Zdecyduj, czy nowa nazwa oznacza \
dokładnie ten sam produkt, co jeden ze znanych składników. Pomyśl, czy w sklepie kupuje się to samo.

Ten sam produkt to: inna forma gramatyczna, liczba mnoga, zdrobnienie, synonim, nazwa regionalna \
albo określenie porcji czy kawałka tego samego produktu.
Inny produkt to: produkt z innego surowca, przetworzony (np. suszony, kiszony, mielony) albo o innych alergenach. \
Podobna nazwa nie wystarcza.
W razie wątpliwości odpowiedz NOWY.

Znane składniki:
{catalog}

Nowa nazwa: {name}

Odpowiedz nazwą znanego składnika albo NOWY."""


def ask(model, catalog, name, cpu):
    schema = {
        "type": "object",
        "properties": {"answer": {"type": "string", "enum": catalog + [NEW]}},
        "required": ["answer"],
    }
    body = {
        "model": model,
        "messages": [{"role": "user", "content": PROMPT.format(catalog="\n".join(catalog), name=name)}],
        "format": schema,
        "stream": False,
        "think": False,
        "options": {"temperature": 0, "seed": 1} | ({"num_gpu": 0} if cpu else {}),
    }
    request = urllib.request.Request(
        "http://127.0.0.1:11434/api/chat", json.dumps(body).encode(), {"Content-Type": "application/json"})
    start = time.perf_counter()
    with urllib.request.urlopen(request, timeout=300) as response:
        content = json.load(response)["message"]["content"]
    return json.loads(content)["answer"], time.perf_counter() - start


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser()
    parser.add_argument("model")
    parser.add_argument("--cpu", action="store_true", help="bez karty graficznej")
    parser.add_argument("--limit", type=int, help="tylko pierwsze N przypadków, do pomiaru czasu")
    args = parser.parse_args()

    folder = pathlib.Path(__file__).parent
    catalog = (folder / "catalog.txt").read_text(encoding="utf-8").split("\n")
    catalog = [name for name in catalog if name]
    with open(folder / "cases.csv", encoding="utf-8", newline="") as file:
        cases = list(csv.DictReader(file))[: args.limit]

    ask(args.model, catalog, "woda", args.cpu)  # rozgrzewka: ładowanie modelu nie wchodzi do czasu
    wrong_merges, missed, times = [], [], []
    for case in cases:
        answer, seconds = ask(args.model, catalog, case["name"], args.cpu)
        times.append(seconds)
        if answer == case["expected"]:
            continue
        (missed if answer == NEW else wrong_merges).append(f'{case["name"]} -> {answer}')

    variants = sum(case["expected"] != NEW for case in cases)
    recognized = variants - len(missed) - sum(
        case["expected"] != NEW and any(w.startswith(case["name"] + " -> ") for w in wrong_merges) for case in cases)
    print(f"{args.model}{' (CPU)' if args.cpu else ''}: {len(cases)} nazw")
    print(f"  rozpoznane odmiany: {recognized}/{variants}")
    print(f"  błędne połączenia: {len(wrong_merges)} {wrong_merges}")
    print(f"  przeoczone odmiany: {len(missed)} {missed}")
    print(f"  czas: mediana {statistics.median(times):.2f} s, najdłużej {max(times):.2f} s")


if __name__ == "__main__":
    main()
