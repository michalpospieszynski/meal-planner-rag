#!/usr/bin/env bash
# Próbne odtworzenie na własnym komputerze. Działa w kontenerze, polecenie jest w docs/wdrozenie.md.
# Zastępuje tylko bazę restore_test.
set -euo pipefail

copy=${1:?Podaj nazwę pliku kopii}
export PGHOST=127.0.0.1 PGUSER=mealplanner

# Zmieniona lub ucięta kopia kończy się tu błędem, zanim cokolwiek trafi do bazy.
openssl cms -decrypt -binary -inform DER -inkey /backup/backup.key -in "/backup/$copy" -out /tmp/db.dump

dropdb --if-exists restore_test
createdb restore_test
pg_restore --no-owner --exit-on-error -d restore_test /tmp/db.dump

psql -d restore_test -P pager=off -c "
  select (select count(*) from app_user) as konta,
         (select count(*) from recipe) as przepisy,
         (select count(*) from recipe_embedding) as embeddingi,
         (select count(*) from saved_plan) as ulubione_plany,
         (select max(version::int) from flyway_schema_history where success) as migracja"
