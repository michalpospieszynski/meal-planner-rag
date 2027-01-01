# Wdrożenie na VPS

Decyzje: [ADR 0003](adr/0003-wdrozenie-na-vps.md) i [ADR 0010](adr/0010-wdrozenie-przez-ssh.md).

## Jak wdrożyć
GitHub > Actions > Deploy > Run workflow, gałąź `main`. Pierwsze wdrożenie trwa dłużej, bo serwer pobiera model wyszukiwania.

Workflow sprawdza DNS i serwer, uruchamia testy, buduje obraz, wysyła go i uruchamia `deploy/deploy.sh`. Na końcu sprawdza
stronę przez HTTPS i klucz do modelu językowego (ADR 0011).

## Czego potrzebuje
- DNS: rekord `A` `meal-planner` z adresem serwera, w Cloudflare w trybie **DNS only**
- serwer: Docker z Compose, użytkownik `deploy` w grupie `docker`, z zewnątrz otwarte porty 80, 443 i SSH
- wspólne przepisy: plik `private/recipes.json` w katalogu aplikacji na serwerze, w formacie `data/recipes.json`.
  Musi być czytelny dla wszystkich (`644`), bo aplikacja działa na własnym koncie. Bez niego wdrożenie się zatrzyma
  (ADR 0014)
- środowisko `production` w GitHubie:

| Zmienne | Sekrety |
|---|---|
| `DEPLOY_HOST`, `DEPLOY_PORT`, `DEPLOY_USER` | `DEPLOY_SSH_KEY`, `DEPLOY_KNOWN_HOSTS` |
| `MEALPLANNER_AUTH0_ISSUER`, `MEALPLANNER_AUTH0_CLIENT_ID` | `MEALPLANNER_ADMIN_EMAIL`, `MEALPLANNER_AUTH0_CLIENT_SECRET`, `MEALPLANNER_ANTHROPIC_API_KEY`, `MEALPLANNER_RESEND_API_KEY` |

- Auth0: adresy produkcyjne z [logowanie.md](logowanie.md)

## Co jest na serwerze
Wszystko w `~/meal-planner` użytkownika `deploy`. `app.env` powstaje od nowa przy każdym wdrożeniu. `db.env` zawiera hasło
bazy i powstaje raz: **bez niego aplikacja nie połączy się z istniejącą bazą.** Z internetu widać tylko Caddy.

Logi aplikacji, na serwerze jako `deploy`:

```bash
docker logs --tail 100 meal-planner-app-1
```

Log wdrożenia na GitHubie jest publiczny, więc import podaje w nim tylko liczby, np. ile składników nie ma alergenów.
Nazwy i opisy błędów pokaże import tego samego pliku na własnym komputerze z opcją
`--logging.level.pl.mpospieszynski.mealplanner.ingestion=debug`.

## Przegląd ustawień serwera (krok 10.3b, odłożony)
Polecenie tylko czyta ustawienia i nie pokazuje haseł ani kluczy. Uruchom je na serwerze jako root (`sudo -i`):

```bash
echo "== System"; . /etc/os-release; echo "$PRETTY_NAME"; uptime -p; df -h / | tail -1
echo "== SSH"; sshd -T | grep -E '^(port|permitrootlogin|passwordauthentication|kbdinteractiveauthentication|pubkeyauthentication|maxauthtries) '
echo "== Klucze SSH (liczba, z restrict)"; for f in /root/.ssh/authorized_keys /home/*/.ssh/authorized_keys; do [ -f "$f" ] && echo "$f: $(grep -cE '^[^#]*(ssh-|ecdsa-)' "$f"), $(grep -c '^restrict' "$f")"; done
echo "== Zapora"; ufw status verbose 2>/dev/null || echo "brak ufw"
echo "== Otwarte porty"; ss -tlnH | awk '{print $4}' | sort -u
echo "== Aktualizacje"; systemctl is-enabled unattended-upgrades; cat /etc/apt/apt.conf.d/20auto-upgrades 2>/dev/null
ls -l --time-style=long-iso /var/log/unattended-upgrades/unattended-upgrades.log 2>/dev/null | awk '{print "Ostatni przebieg:", $6, $7}'
echo "Do pobrania: $(apt list --upgradable 2>/dev/null | grep -c upgradable)"; ls /var/run/reboot-required 2>/dev/null
echo "== fail2ban"; systemctl is-active fail2ban
echo "== Grupy"; getent group sudo docker
echo "== Pliki z hasłami"; stat -c '%a %U %n' /home/deploy/meal-planner/*.env
```

Oczekiwany wynik:
- logowanie hasłem i na konto root wyłączone, klucz użytkownika `deploy` z opcją `restrict`
- zapora włączona, otwarte tylko SSH, 80 i 443
- automatyczne aktualizacje włączone, pliki `.env` z prawami `600`

## Czego jeszcze nie ma
Kopii zapasowych i powiadomień o awarii. Do tego czasu dane na serwerze traktuj jako próbne.
