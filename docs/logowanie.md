# Konfiguracja logowania

Decyzja i powody: [ADR 0009](adr/0009-logowanie-przez-auth0.md).

## Próby bez Auth0
Profil `local-login` loguje stałego użytkownika testowego, a serwer słucha tylko na 127.0.0.1:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local-login"
```

Tego profilu wymagają też skrypty pomiarowe `evaluation/*/run.py`, które łączą się z aplikacją.

## Auth0
1. Załóż konto na https://auth0.com. Przy tworzeniu dzierżawy (tenant) wybierz region Europe. Nazwy nie da się później zmienić.
2. Applications > Create Application > **Regular Web Application**.
3. W zakładce **URLs** aplikacji (dawniej były w Settings) wpisz i zapisz przyciskiem Save:
   - Allowed Callback URLs: `http://localhost:8080/login/oauth2/code/auth0`
   - Allowed Logout URLs: `http://localhost:8080/`
4. W zakładce Connections aplikacji włącz bazę z hasłami (Username-Password-Authentication) i Google (google-oauth2).
   Na próbę wystarczą wbudowane klucze Google.
5. Ustaw zmienne środowiskowe. Domain, Client ID i Client Secret są w zakładce Settings.
   Sekretu nie wpisuj do repozytorium ani do rozmowy.

| Zmienna | Wartość |
|---|---|
| `MEALPLANNER_AUTH0_ISSUER` | `https://DOMAIN/`, z `https://` i ukośnikiem na końcu |
| `MEALPLANNER_AUTH0_CLIENT_ID` | Client ID |
| `MEALPLANNER_AUTH0_CLIENT_SECRET` | Client Secret |
| `MEALPLANNER_ADMIN_EMAIL` | adres, którym zaloguje się administrator |

6. W nowym terminalu uruchom aplikację i otwórz http://localhost:8080 (nie `127.0.0.1`, bo adres powrotu musi się zgadzać):

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=auth0"
```

Rejestrując się hasłem, administrator musi najpierw kliknąć link z wiadomości od Auth0 i zalogować się ponownie.
Wcześniej jego konto też czeka na zatwierdzenie.

### Gdy coś nie działa
- **`Could not resolve placeholder 'MEALPLANNER_...'`**: program uruchomiony przed ustawieniem zmiennych ich nie widzi.
  Zamknij IntelliJ całkowicie (File > Exit, nie samo okno projektu) i otwórz ponownie. To samo dotyczy otwartych terminali.
- **`Callback URL mismatch`**: w Allowed Callback URLs w Auth0 brakuje dokładnie
  `http://localhost:8080/login/oauth2/code/auth0` albo zmiany nie zapisano przyciskiem Save (zakładka URLs). Liczy się też
  port i `http`. Ten sam błąd pojawi się, gdy otworzysz stronę przez `127.0.0.1`.

## Zatwierdzanie kont
Administrator widzi u góry strony przycisk „Konta” z liczbą czekających osób. Może zatwierdzić konto, odrzucić je
albo później odebrać dostęp; zmiana działa od razu. Gdy nowa osoba
zaloguje się pierwszy raz, administrator dostaje e-mail przez Resend (zmienna `MEALPLANNER_RESEND_API_KEY`; bez niej
nic nie wychodzi). Przy koncie z niepotwierdzonym adresem strona
ostrzega, bo ktoś mógł wpisać cudzy e-mail.

Administratorem jest tylko konto z potwierdzonym adresem z `MEALPLANNER_ADMIN_EMAIL`. Własnego dostępu nie może odebrać.

## Usuwanie konta
Każdy może usunąć swoje konto na stronie: w „Preferencjach”, a przed zatwierdzeniem pod komunikatem o stanie konta.
Konto w Auth0 zostaje; administrator może je skasować w User Management > Users. Z profilem `local-login` konto testowe
wraca dopiero po ponownym uruchomieniu aplikacji.

## Przed publicznym uruchomieniem
- własne klucze Google (adres powrotu w Google Cloud: `https://DOMAIN/login/callback`): ustawione
- publikacja aplikacji w Google (Odbiorcy > Opublikuj aplikację); bez niej zalogują się tylko osoby z listy testowej.
  Google wymaga adresu strony głównej i polityki prywatności (`/privacy.html`)
- własna poczta w Auth0, bo wbudowana służy tylko do prób: ustawiony Resend
- adresy z prawdziwą domeną (dopisane w Auth0 obok lokalnych):
  - Allowed Callback URLs: `https://meal-planner.mpospieszynski.pl/login/oauth2/code/auth0`
  - Allowed Logout URLs: `https://meal-planner.mpospieszynski.pl/`
