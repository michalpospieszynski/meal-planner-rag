# ADR 0009: Logowanie przez Auth0, konta zatwierdza administrator

Status: przyjęte (2026-12-31)

## Kontekst
Przepisy, preferencje i oceny dań mają należeć do konkretnych osób, a aplikacja na serwerze nie może być otwarta
dla każdego. Autor chce logowania kontem Google oraz e-mailem i hasłem, a nowe konto ma działać dopiero po jego
zatwierdzeniu.

## Rozważane warianty
- Google bezpośrednio: najprostsze i darmowe, ale wymaga konta Google
- Auth0: Google oraz e-mail z hasłem, potwierdzanie adresu i odzyskiwanie hasła po stronie dostawcy;
  darmowy plan do 25 000 aktywnych użytkowników miesięcznie
- Keycloak na VPS: pełna kontrola, ale ponad 1 GB pamięci i własne aktualizacje
- własne hasła: najwięcej kodu, za którego błędy odpowiadamy sami

## Decyzja
- Auth0 przez standard OIDC i `spring-boot-starter-security-oauth2-client`, bez biblioteki Auth0.
- Sesja w ciasteczku, a tokeny zostają na serwerze. Strona nie ma do nich dostępu.
- Osobę rozpoznajemy po parze dostawca i numer konta (`iss`, `sub`), nie po adresie e-mail.
- Nowe konto ma status „oczekuje”. Status sprawdzamy w bazie przy każdym żądaniu, więc odebranie dostępu działa od razu.
- Konto z adresem z `MEALPLANNER_ADMIN_EMAIL` jest zatwierdzone od razu, ale tylko gdy dostawca potwierdził adres.
  Inaczej ktoś mógłby zarejestrować się hasłem na cudzy adres.
- Bez logowania dostępne są tylko pliki strony, samo logowanie i `/actuator/health`. Nowy endpoint jest domyślnie zamknięty.
- Bez profilu `auth0` lub `local-login` nikt nie wejdzie. `local-login` to stały użytkownik do prób: serwer słucha
  wtedy tylko na 127.0.0.1, a połączenie obu profili zatrzymuje start.

## Konsekwencje
- plus: nie przechowujemy haseł, a zmiana dostawcy to głównie inna konfiguracja (istniejące konta trzeba by wtedy powiązać)
- minus: zależność od zewnętrznej usługi; bez niej nikt nowy się nie zaloguje
- minus: ta sama osoba przez Google i przez hasło to dwa konta, każde do zatwierdzenia
- sesje były w pamięci, więc restart wylogowywał wszystkich; od kroku 8.3 są w bazie (Spring Session JDBC) i wygasają
  po 30 minutach bez użycia; są w nich dane z logowania, w tym adres e-mail
- przed publicznym uruchomieniem potrzebne są własne klucze Google i własny serwer SMTP w Auth0;
  wbudowane służą tylko do prób
