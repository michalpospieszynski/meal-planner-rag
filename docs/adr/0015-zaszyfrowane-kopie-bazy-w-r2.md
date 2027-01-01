# ADR 0015: zaszyfrowane kopie bazy w Cloudflare R2

Status: przyjęte (2027-01-01)

## Kontekst
Baza na serwerze ma konta, preferencje, własne przepisy i ulubione plany, których nie da się odtworzyć z repozytorium.
Kopia musi przetrwać awarię serwera, włamanie na niego i pomyłkę (ADR 0003). Repozytorium i logi GitHuba są publiczne.

## Rozważane warianty
| Wariant | Za | Przeciw |
|---|---|---|
| kopia VPS u dostawcy serwera | nic do napisania | to samo konto i centrum danych, krótka historia |
| cron na serwerze | proste, niezależne od GitHuba | klucz do magazynu leży na serwerze, a o błędzie nikt się nie dowie |
| GitHub Actions i artefakty | bez nowej usługi | repozytorium jest publiczne, więc pliki pobierze każdy zalogowany |
| GitHub Actions i Cloudflare R2 | osobny dostawca, e-mail o błędzie, blokada usuwania, darmowe 10 GB | harmonogram zależy od GitHuba |

## Decyzja
Workflow Backup codziennie robi na serwerze zrzut `pg_dump`, odczytuje go w całości na próbę, szyfruje i wysyła do R2.
- Szyfruje serwer, kluczem publicznym (CMS, AES-256-GCM). Klucz prywatny ma tylko autor, poza serwerem i GitHubem.
  `openssl` jest już na serwerze, więc nie dochodzi nowe narzędzie. GCM wykrywa też zmienioną lub uciętą kopię.
- Klucz do R2 ma tylko GitHub. Z przejętego serwera nie da się usunąć wcześniejszych kopii.
- Blokada w R2 nie pozwala usunąć ani nadpisać kopii przez 30 dni, a potem R2 usuwa ją samo.
- Kopia nie zawiera sesji logowania. Po odtworzeniu trzeba zalogować się ponownie.

## Konsekwencje
- plus: awaria serwera kosztuje najwyżej zmiany od ostatniej kopii, zwykle z jednej doby
- minus: bez klucza prywatnego i jego hasła kopie są bezużyteczne
- minus: po 60 dniach bez zmian w publicznym repozytorium GitHub wyłącza harmonogram; gdyby nikt tego nie zauważył przez
  kolejne 30 dni, R2 usunęłoby ostatnią kopię
- minus: dane usuniętego konta zostają w kopiach około 30 dni (opisane w polityce prywatności)
- minus: pliku ze wspólnymi przepisami i sekretów nie ma w kopii; autor trzyma je osobno
