# Założenia

## Cel
Użytkownik podaje liczbę dni, preferencje i ograniczenia. System proponuje plan posiłków
złożony z przepisów zapisanych w bazie, z uzasadnieniem wyboru.

Przykład: "Plan na 4 dni, obiady do 40 minut, bez orzechów, dużo warzyw, ryba najwyżej raz".

## Wymagania ustalone
- Spring AI i PostgreSQL jako baza wektorowa
- przechowywanie przepisów
- plan posiłków na najbliższe dni, domyślnie na cały dzień (śniadanie, obiad, kolacja);
  użytkownik może poprosić o inny zakres, np. same obiady
- mechanizm rerankingu
- mierzona jakość odpowiedzi
- modele najpierw za darmo, przez Ollamę; płatne API tylko wtedy, gdy pomiar pokaże, że jest potrzebne;
  pokazał to dla rozpoznawania składników (ADR 0005)
- architektura zgodna z dobrymi praktykami dla takich rozwiązań
- plan korzysta z produktów z Lidla i Biedronki i dąży do zużycia całych zakupów,
  żeby nie marnować jedzenia i pieniędzy
- zakupy w miarę możliwości w jednym sklepie; podział na dwa tylko z konieczności,
  gdy z produktów żadnego pojedynczego sklepu nie da się ułożyć planu spełniającego ograniczenia
- prosta aplikacja do dodawania przepisu ze zdjęcia, obrazka lub PDF: odczytuje przepis,
  dopytuje o brakujące szczegóły i zapisuje go w bazie
- dodawanie przepisu przez wklejenie linku do strony, z tym samym dopytywaniem o braki
- zdalny dostęp dla użytkowników, wdrożenie na VPS (ADR 0003)
- logowanie; każdy użytkownik ma własne preferencje i przepisy
- na życzenie dokument PDF z listą zakupów do wydruku
- aplikacja mobilna jako PWA (strona instalowana na telefonie): korzystanie z planera oraz dodawanie przepisu ze zdjęcia lub pliku

## Proponowany zakres pierwszej wersji
- import przepisów i dodawanie pojedynczego przepisu przez REST
- dodawanie przepisu z pliku, z zatwierdzeniem przez użytkownika przed zapisem
- katalog produktów ze sklepów, prowadzony ręcznie
- wyszukiwanie przepisów
- generowanie planu z listą zakupów i resztkami, wymiana pojedynczego posiłku
- ewaluacja uruchamiana jedną komendą
- konta użytkowników, aplikacja na telefon, wdrożenie na VPS

Poza zakresem: publikacja w sklepach z aplikacjami, zakupy online, porady dietetyczne.

## Otwarte decyzje
| # | Decyzja | Propozycja | Dlaczego |
|---|---|---|---|
| 1 | Język przepisów | polski | produkty z Lidla i Biedronki mają polskie nazwy; sprawdzić obsługę polskiej odmiany w wyszukiwaniu pełnotekstowym |
| 2 | Źródło przepisów | własne lub zbiór z licencją pozwalającą na publikację | repo będzie publiczne, więc bez przepisów zeskanowanych z książek |
| 3 | Dostawca modeli | embeddingi: `bge-m3` (ADR 0004); model językowy: lokalnie `gemma4:e4b`, na serwerze Claude Haiku 5.5 (ADR 0011) | na VPS bez GPU model 8B byłby za wolny; płatne API to szacunkowo ok. 2 USD za 1000 planów; jakość po polsku trzeba zmierzyć; model embeddingów musi być ten sam w obu miejscach |
| 4 | Reranker | domyślnie wyłączony, `d1:3b` na życzenie (ADR 0007) | poprawa nie jest wykazana, a na procesorze reranking jest wolny |
| 5 | Technologia PWA | na razie obecna strona z manifestem, bez frameworka i pracy offline; reszta do ustalenia w etapie 8 | aplikacja korzysta z REST + OpenAPI; natywna może później użyć tego samego API |
| 6 | Cel zużycia zakupów | minimum resztek liczone w złotówkach, a do czasu poznania cen w opakowaniach (ADR 0008) | zero resztek nie zawsze jest możliwe przy stałych gramaturach |
| 7 | Produkty trwałe (olej, mąka, przyprawy) | przechodzą do spiżarni, nie liczą się jako resztki | nie da się ich zużyć w kilka dni |
| 8 | Źródło danych o produktach | gramatury z eksportu Open Food Facts (ODbL), braki oszacowane; ceny do ustalenia | nie znaleźliśmy publicznego API sklepów; Open Food Facts nie ma cen, a Open Prices dla Polski jest niesprawdzone |
| 9 | Liczba osób | użytkownik podaje w zapytaniu, a gdy nie poda, system dopytuje | wpływa na przeliczanie porcji i zużycie opakowań |
| 10 | Logowanie | gotowy dostawca tożsamości (OIDC), wybór w ADR | nie przechowujemy haseł; koszt dostawcy do sprawdzenia |
| 11 | Widoczność przepisów | wspólne dla wszystkich, a dodane przez użytkownika tylko dla niego | prywatność i prawa autorskie do dodanych przepisów |
| 12 | Dane o alergiach | zgoda, usuwanie konta z danymi, informacja o przekazaniu treści dostawcy modelu | mogą być danymi o zdrowiu w rozumieniu RODO |
| 13 | Ochrona przed kosztami API | limit zapytań na użytkownika | publiczny dostęp może nabić rachunek |
| 14 | Wartości odżywcze planu | osobny etap po 5: kalorie, białko, tłuszcze, węglowodany i błonnik na osobę, z celem dziennym; mikroskładniki najpierw tylko informacyjnie | dziś algorytm ich nie zna, a w danych ich nie ma; źródło i licencję danych trzeba sprawdzić; to szacunek, a nie porada dietetyczna |
| 15 | Oceny dań | ocena na plus lub minus zapisana przy koncie; lubiane danie ma niższy koszt w algorytmie, a nielubiane trafia do planu tylko z konieczności | ocena nie omija twardych ograniczeń; siła wpływu jest zmierzona (`ewaluacja.md`), a większa dawała monotonne plany |
| 16 | Składnik bez produktu w katalogu | przepis nie znika z planów (ustalone przez autora); szczegóły w kroku 7.5 | pełna baza produktów obu sklepów jest trudna do zebrania, a ukrywanie odrzuciłoby zbyt wiele przepisów |
| 17 | Dania wspólne i własne | plan korzysta z obu; własne mają premię jak polubione, a użytkownik może wybrać tylko własne (ustalone przez autora); szczegóły w kroku 7.6 | użytkownik dodaje dania, które chce jeść |