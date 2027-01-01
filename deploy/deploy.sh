#!/usr/bin/env bash
# Działa na serwerze w ~/meal-planner. Uruchamia go workflow Deploy po skopiowaniu plików.
set -euo pipefail
cd "$(dirname "$0")"
umask 077

# Wspólne przepisy serwera są poza repozytorium (ADR 0014). Bez nich import wczytałby przepisy testowe.
if [ ! -s private/recipes.json ]; then
  echo "Brakuje $PWD/private/recipes.json. Aplikacja i baza bez zmian." >&2
  exit 1
fi

# Hasło powstaje raz i nie opuszcza serwera. Baza jest widoczna tylko dla aplikacji.
if [ ! -f db.env ]; then
  password=$(openssl rand -hex 24)
  echo "DB_PASSWORD=$password" > db.env
fi

compose() {
  docker compose --env-file db.env --env-file app.env "$@"
}

compose up -d --wait db ollama
compose exec -T ollama ollama pull bge-m3 < /dev/null
# Bezpieczne do powtarzania: aktualizuje wspólne przepisy i produkty, a przepisów użytkowników nie rusza.
# Wspólne przepisy, których nie ma w pliku, usuwa.
compose run --rm -T -v "$PWD/private/recipes.json:/app/private/recipes.json:ro" app \
  --spring.profiles.active=import --mealplanner.import-file=private/recipes.json < /dev/null
compose up -d --wait --remove-orphans
# Zmiana samego pliku nie uruchamia proxy ponownie, więc wczytuje go tu bez przerwy w działaniu.
compose exec -T proxy caddy reload --config /etc/caddy/Caddyfile < /dev/null
docker image prune -f --filter label=app=meal-planner
compose ps
