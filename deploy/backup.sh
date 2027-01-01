#!/usr/bin/env bash
# Działa na serwerze. Uruchamia go workflow Backup i odbiera zaszyfrowaną kopię ze standardowego wyjścia.
set -euo pipefail
cd "$(dirname "$0")"
umask 077

db=meal-planner-db-1
dump=$(mktemp)
trap 'rm -f "$dump"' EXIT

# Bez sesji logowania: po odtworzeniu wystarczy zalogować się ponownie.
docker exec "$db" pg_dump -U mealplanner -Fc --exclude-table-data='spring_session*' mealplanner > "$dump"

# Odczytuje całą kopię. Pusta baza też jest błędem, bo jej kopie po 30 dniach zastąpiłyby dobre.
recipes=$(docker exec -i "$db" pg_restore -f - < "$dump" |
  awk '/^COPY public\.recipe / {data = 1; next} /^\\\.$/ {data = 0} data {n++} END {print n + 0}')
if [ "$recipes" -eq 0 ]; then
  echo "W kopii nie ma żadnego przepisu." >&2
  exit 1
fi
echo "Kopia: $(($(stat -c %s "$dump") / 1024)) KB, przepisy odczytane" >&2

# Na serwerze jest tylko klucz publiczny, więc tej kopii nie da się tu odczytać.
openssl cms -encrypt -binary -outform DER -aes-256-gcm -in "$dump" backup.crt
