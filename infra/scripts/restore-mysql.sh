#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -lt 2 ] || [ "$2" != "--confirm" ]; then
  echo "Usage: $0 <path-to-backup.sql.gz> --confirm"
  echo "Example: $0 ./backups/mysql/20261216_020000/roastrush_order_db_20261216_020000.sql.gz --confirm"
  exit 1
fi

ARCHIVE_FILE="$1"
MYSQL_HOST="${MYSQL_HOST:-localhost}"
MYSQL_PORT="${MYSQL_PORT:-3306}"
MYSQL_USER="${MYSQL_USER:-root}"
MYSQL_PASSWORD="${MYSQL_PASSWORD:-roastrush_root_2026}"

if [ ! -f "$ARCHIVE_FILE" ]; then
  echo "[restore] Error: Backup file not found: $ARCHIVE_FILE"
  exit 1
fi

if [ -f "${ARCHIVE_FILE}.sha256" ]; then
  echo "[restore] Verifying SHA-256 checksum..."
  sha256sum -c "${ARCHIVE_FILE}.sha256"
else
  echo "[restore] Warning: No .sha256 file found alongside ${ARCHIVE_FILE}; proceeding cautiously."
fi

echo "[restore] Restoring ${ARCHIVE_FILE} into ${MYSQL_HOST}:${MYSQL_PORT}..."
gunzip -c "$ARCHIVE_FILE" | MYSQL_PWD="$MYSQL_PASSWORD" mysql -h "$MYSQL_HOST" -P "$MYSQL_PORT" -u "$MYSQL_USER"
echo "[restore] Restore completed successfully."

