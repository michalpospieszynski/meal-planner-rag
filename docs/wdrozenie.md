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

- kopie bazy: osobne wartości, opisane [niżej](#kopie-bazy)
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

## Kopie bazy
Workflow Backup działa codziennie około 4:23 i wysyła zaszyfrowaną kopię do Cloudflare R2 (ADR 0015). Przed ryzykowną zmianą
uruchom go ręcznie: Actions > Backup > Run workflow. Gdy się nie uda, GitHub wysyła e-mail autorowi harmonogramu. Po 60 dniach
bez zmian w repozytorium GitHub wyłącza harmonogram i trzeba go włączyć na stronie workflow.

### Jednorazowe przygotowanie
Polecenia są dla PowerShella i wymagają Dockera.

1. Para kluczy. `openssl` zapyta o nowe hasło do klucza. **Nie powtarzaj tego polecenia później: nadpisze klucz, a starszych
   kopii nie da się już odczytać.**

```powershell
docker run --rm -it -v "${HOME}\meal-planner-kopie:/backup" pgvector/pgvector:0.8.7-pg19 openssl req -x509 -newkey rsa:4096 -sha256 -days 3650 -subj "/CN=meal-planner-backup" -keyout /backup/backup.key -out /backup/backup.crt
```

   Plik `backup.key` i jego hasło zapisz w menedżerze haseł. Nie trafiają na serwer ani do GitHuba.

2. W Cloudflare, **R2 object storage**:
   - utwórz bucket, a w **Location** wybierz **Specify jurisdiction** i Unię Europejską; później nie da się tego zmienić
   - **Settings > Bucket lock rules**: reguła na 30 dni dla wszystkich plików
   - **Settings > Object Lifecycle Rules**: usuwanie plików po 30 dniach
   - **Overview > Manage** przy API Tokens: token **Object Read & Write** tylko do tego bucketu

3. W GitHubie, środowisko `production`:

| Nazwa | Rodzaj | Wartość |
|---|---|---|
| `BACKUP_CERTIFICATE` | zmienna | cała treść pliku `backup.crt` |
| `BACKUP_BUCKET` | zmienna | nazwa bucketu |
| `BACKUP_ENDPOINT` | sekret | `https://<id konta>.eu.r2.cloudflarestorage.com`, bez nazwy bucketu |
| `BACKUP_ACCESS_KEY_ID` | sekret | Access Key ID z tokenu |
| `BACKUP_SECRET_ACCESS_KEY` | sekret | Secret Access Key z tokenu |

### Próbne odtworzenie
Pobierz kopię z panelu R2 do `meal-planner-kopie` w katalogu domowym i uruchom w katalogu repozytorium, przy działającej
lokalnej bazie. Skrypt zastępuje tylko bazę `restore_test` i pokazuje liczby wierszy.

```powershell
docker run --rm -it --network container:meal-planner-rag-db-1 -v "${HOME}\meal-planner-kopie:/backup:ro" -v "${PWD}\deploy\restore.sh:/restore.sh:ro" pgvector/pgvector:0.8.7-pg19 bash /restore.sh NAZWA_PLIKU.cms
```

Potem uruchom na niej aplikację, pod adresem `http://localhost:8096`:

```powershell
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:5433/restore_test"; .\mvnw spring-boot:run "-Dspring-boot.run.profiles=local-login" "-Dspring-boot.run.arguments=--server.port=8096"
```

Po próbie usuń bazę, bo zawiera dane użytkowników, i zamknij to okno PowerShella:

```powershell
docker exec meal-planner-rag-db-1 dropdb -U mealplanner restore_test
```

### Po awarii
Na nowym serwerze najpierw przygotuj to, co opisuje [Czego potrzebuje](#czego-potrzebuje), i uruchom workflow Deploy.

1. Na własnym komputerze odszyfruj kopię do pliku `db.dump`:

```powershell
docker run --rm -it -v "${HOME}\meal-planner-kopie:/backup" pgvector/pgvector:0.8.7-pg19 openssl cms -decrypt -binary -inform DER -inkey /backup/backup.key -in /backup/NAZWA_PLIKU.cms -out /backup/db.dump
```

2. Wgraj `db.dump` na serwer do `/home/deploy` i wykonaj jako root. Dotychczasowa baza zostaje jako `mealplanner_old`.
   Gdy któryś krok się nie uda, następne się nie wykonają:

```bash
bash -e <<'KONIEC'
docker stop meal-planner-app-1
docker exec meal-planner-db-1 createdb -U mealplanner mealplanner_new
docker exec -i meal-planner-db-1 pg_restore -U mealplanner --no-owner --exit-on-error -d mealplanner_new < /home/deploy/db.dump
docker exec meal-planner-db-1 psql -U mealplanner -d postgres -c "alter database mealplanner rename to mealplanner_old" -c "alter database mealplanner_new rename to mealplanner"
docker start meal-planner-app-1
KONIEC
```

3. Sprawdź stronę i usuń `db.dump` z serwera i z komputera.
4. Konto usunięte po zrobieniu kopii wróciło. Jeśli `mealplanner_old` ma dane, porównaj w obu bazach tabelę `app_user`
   i usuń takie konta jeszcze raz. Dopiero potem usuń `mealplanner_old`.
5. Uruchom Deploy, żeby wspólne przepisy i struktura bazy były aktualne.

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
Powiadomień o awarii. Próba na prawdziwej kopii z serwera też jest przed nami, do tego czasu dane na serwerze traktuj jako
próbne.
