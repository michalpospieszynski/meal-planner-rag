# ADR 0010: Wdrożenie z GitHub Actions przez SSH

Status: przyjęte (2026-12-31)

## Kontekst
Aplikacja ma działać na VPS (ADR 0003) pod `meal-planner.mpospieszynski.pl`. Autor chce wdrażać bez logowania na serwer.

## Rozważane warianty
| Wariant | Za | Przeciw |
|---|---|---|
| obraz wysyłany przez SSH | bez dodatkowej usługi i jej hasła na serwerze | przy każdym wdrożeniu idzie cały obraz |
| rejestr obrazów GitHuba | serwer pobiera tylko zmienione warstwy | mały darmowy limit dla prywatnego repozytorium, hasło na serwerze |
| budowanie na serwerze | bez wysyłania obrazu | serwer potrzebuje kodu i mocy na budowanie |

## Decyzja
Ręcznie uruchamiany workflow buduje i testuje kod z `main`, wysyła obraz przez SSH i uruchamia Docker Compose.
HTTPS zapewnia Caddy. Modele działają na tym samym serwerze przez Ollamę, dopóki pomiar nie pokaże, że są za wolne.

## Konsekwencje
- plus: na serwer trafia tylko kod scalony do `main`, który przeszedł testy
- plus: hasło bazy powstaje na serwerze i nigdzie indziej go nie ma
- minus: przy wdrożeniu aplikacja ma krótką przerwę; od kroku 8.3 Caddy przytrzymuje żądania do minuty, a sesje są w bazie
- minus: żądanie, które trwa w chwili zatrzymania aplikacji, może się nie udać
- minus: użytkownik `deploy` steruje Dockerem, czyli ma w praktyce prawa roota; jego klucz jest tylko w sekretach GitHuba
- cofnięcie wersji to cofnięcie zmiany w `main` i ponowne wdrożenie; migracji bazy to nie cofa
