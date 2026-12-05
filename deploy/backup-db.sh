#!/usr/bin/env bash
# Dumps the database to /opt/voltdrive/backups (keeps 14 days) and, if BACKUP_BUCKET is set,
# uploads the dump to OCI Object Storage using the VM's instance principal.
# Run from cron, e.g.:
#   30 2 * * * /opt/voltdrive/app/deploy/backup-db.sh >> /opt/voltdrive/backups/backup.log 2>&1
set -euo pipefail
# Dumps hold customer data and password hashes: owner-only for the directory and every file.
umask 077

cd "$(dirname "$0")/.."
BACKUP_DIR="${BACKUP_DIR:-/opt/voltdrive/backups}"
KEEP_DAYS="${KEEP_DAYS:-14}"
BACKUP_BUCKET="${BACKUP_BUCKET:-}"

mkdir -p "$BACKUP_DIR"
chmod 700 "$BACKUP_DIR"
file="$BACKUP_DIR/springdb-$(date +%Y%m%d-%H%M%S).sql.gz"

docker compose -f docker-compose.prod.yml exec -T postgres \
  sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" --no-owner' | gzip > "$file.partial"
mv "$file.partial" "$file"
echo "$(date '+%F %T') wrote $file ($(du -h "$file" | cut -f1))"

find "$BACKUP_DIR" -name 'springdb-*.sql.gz' -mtime +"$KEEP_DAYS" -delete

if [ -n "$BACKUP_BUCKET" ]; then
  oci os object put --auth instance_principal --bucket-name "$BACKUP_BUCKET" \
    --file "$file" --name "$(basename "$file")" --force >/dev/null
  echo "$(date '+%F %T') uploaded to bucket $BACKUP_BUCKET"
fi
