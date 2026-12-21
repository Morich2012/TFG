#!/bin/sh
# Copia diaria de la base de datos (cron: 0 4 * * * /home/ubuntu/TFG/despliegue/copia-seguridad.sh).
# Guarda 14 días de copias comprimidas en ~/copias. Para restaurar una:
#   gunzip -c ~/copias/tfg-AAAA-MM-DD.sql.gz | docker compose exec -T postgres psql -U tfg -d tfg
set -eu
cd "$(dirname "$0")"
mkdir -p "$HOME/copias"
docker compose exec -T postgres pg_dump -U tfg -d tfg | gzip > "$HOME/copias/tfg-$(date +%F).sql.gz"
find "$HOME/copias" -name 'tfg-*.sql.gz' -mtime +14 -delete
