# ADR 0013: ulubiony plan to pełna kopia

Status: przyjęte (2027-01-01)

## Kontekst
Plan istniał tylko na otwartej stronie. Autor chce wrócić do niego przy gotowaniu, po zakupach, i użyć go w przyszłości.

## Rozważane warianty
| Wariant | Za | Przeciw |
|---|---|---|
| id przepisów, a reszta liczona przy otwarciu | mało miejsca, poprawki przepisów widać od razu | porcje i zakupy mogą nie zgadzać się z tym, co już kupiono; usunięty przepis psuje plan |
| ponowne obliczenie na serwerze przy zapisie | serwer nie ufa treści ze strony | wynik może być inny niż plan, który użytkownik widzi i chce zachować |
| pełna kopia planu ze strony | otwarty plan jest dokładnie taki jak zapisany | większy wiersz, późniejsze poprawki przepisów do niego nie trafią |

## Decyzja
Strona odsyła plan w postaci z `POST /api/plans`, a serwer zapisuje go w kolumnie `jsonb` tabeli `saved_plan`.
- Plan widzi tylko jego właściciel, więc zmieniona treść mogłaby zaszkodzić najwyżej jemu. Strona wstawia teksty bez HTML.
- `id` (UUID) nadaje strona. Ponowiony zapis nie tworzy drugiego planu, a wymiana dania zastępuje zapisany.
- Ostrzeżenia o alergenach zdradzają, czego ktoś unika, więc zapisujemy je tylko przy zgodzie z preferencji. Jej wycofanie
  usuwa je z zapisanych planów w tej samej transakcji. `warnings: null` oznacza „nie wiadomo”, a strona każe wtedy sprawdzić etykiety.
- Treści prośby ani wykluczeń nie zapisujemy.
- Jedna osoba ma najwyżej 50 planów, każdy do miliona znaków.

## Konsekwencje
- plus: odczyt nie zależy od przepisów, produktów ani klas planu, bo serwer oddaje zapisany JSON bez zmian
- minus: strona musi umieć pokazać plan zapisany przez starszą wersję aplikacji
- minus: bez prośby nie da się wymienić dania w planie otwartym z ulubionych
