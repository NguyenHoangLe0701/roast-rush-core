#!/usr/bin/env bash
set -euo pipefail

BACKUP_ROOT="${BACKUP_ROOT:-./backups/mysql}"
RETENTION_DAYS="${RETENTION_DAYS:-14}"
MYSQL_HOST="${MYSQL_HOST:-localhost}"
MYSQL_PORT="${MYSQL_PORT:-3306}"
MYSQL_USER="${MYSQL_USER:-root}"
MYSQL_PASSWORD="${MYSQL_PASSWORD:-roastrush_root_2026}"
S3_BACKUP_BUCKET="${S3_BACKUP_BUCKET:-}"
TIMESTAMP="$(date +%Y%m%d_%H%M%S)"
TARGET_DIR="${BACKUP_ROOT}/${TIMESTAMP}"

DATABASES=(
  "roastrush_auth_db"
  "roastrush_product_db"
  "roastrush_order_db"
  "roastrush_payment_db"
)

mkdir -p "$TARGET_DIR"
echo "[backup] Starting MySQL backup at ${TIMESTAMP} -> ${TARGET_DIR}"

for db in "${DATABASES[@]}"; do
  OUT_FILE="${TARGET_DIR}/${db}_${TIMESTAMP}.sql.gz"
  echo "[backup] Dumping ${db}..."
  MYSQL_PWD="$MYSQL_PASSWORD" mysqldump \
    -h "$MYSQL_HOST" \
    -P "$MYSQL_PORT" \
    -u "$MYSQL_USER" \
    --single-transaction \
    --routines \
    --triggers \
    --databases "$db" | gzip -9 > "$OUT_FILE"

  sha256sum "$OUT_FILE" > "${OUT_FILE}.sha256"

  if [ -n "$S3_BACKUP_BUCKET" ] && command -v aws >/dev/null 2>&1; then
    aws s3 cp "$OUT_FILE" "${S3_BACKUP_BUCKET}/${TIMESTAMP}/"
    aws s3 cp "${OUT_FILE}.sha256" "${S3_BACKUP_BUCKET}/${TIMESTAMP}/"
  fi
done

echo "[backup] Pruning local backups older than ${RETENTION_DAYS} days..."
find "$BACKUP_ROOT" -mindepth 1 -maxdepth 1 -type d -mtime +"$RETENTION_DAYS" -exec rm -rf {} +

echo "[backup] Completed successfully."

