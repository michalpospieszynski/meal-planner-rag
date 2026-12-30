# ADR 0002: Algorytm wybiera przepisy, model opisuje plan

Status: przyjęte (2026-12-30)

## Kontekst
Plan ma spełniać twarde ograniczenia i zużywać całe opakowania. Wymaga to dokładnych obliczeń
na ilościach, cenach i gramaturach, w których modele językowe się mylą.

## Rozważane warianty
1. Model wybiera przepisy, kod sprawdza wynik. Mniej kodu, ale kod może tylko odrzucić
   zły plan, a wynik bywa za każdym razem inny.
2. Algorytm wybiera przepisy, porcje i opakowania, model opisuje wynik.
3. Algorytm przygotowuje kilka planów o podobnych resztkach, model wybiera jeden z nich.

## Decyzja
Wariant 2. Model rozumie prośbę użytkownika i uzasadnia gotowy plan. Algorytm wybiera wyłącznie
spośród przepisów zwróconych przez wyszukiwanie i reranking, z uwzględnieniem ich ocen.

## Konsekwencje
- plus: dokładne i powtarzalne obliczenia, łatwe do przetestowania bez modelu
- plus: do opisu planu może wystarczyć mniejszy, lokalny model
- minus: trzeba napisać algorytm; jego wybór będzie osobnym ADR w etapie 5
- minus: algorytm widzi tylko to, co zapisano w danych i regułach, np. nie zauważy podobnych
  smaków dzień po dniu
- wariant 3 rozważymy, jeśli ewaluacja pokaże słabe dopasowanie planów do preferencji
