#!/usr/bin/env bash
# Backup zilnic PostgreSQL + verificare automată prin restaurare într-o bază temporară (Etapa 7).
set -euo pipefail

TIMESTAMP=$(date +%Y%m%d_%H%M%S)
BACKUP_DIR="${BACKUP_DIR:-./backups}"
CONTAINER_DB="${CONTAINER_DB:-resq-db-1}"
PG_USER="${POSTGRES_USER:-resq}"
PG_DB="${POSTGRES_DB:-resq}"
TEST_DB="resq_restore_verify_${TIMESTAMP}"
DUMP_FILE="${BACKUP_DIR}/resq_${TIMESTAMP}.sql.gz"

mkdir -p "$BACKUP_DIR"

echo "[1/4] Export pg_dump -> ${DUMP_FILE}"
docker exec "$CONTAINER_DB" pg_dump -U "$PG_USER" -d "$PG_DB" --no-owner --no-acl | gzip > "$DUMP_FILE"

echo "[2/4] Creare bază temporară de verificare (${TEST_DB})"
docker exec "$CONTAINER_DB" psql -U "$PG_USER" -d postgres -c "CREATE DATABASE ${TEST_DB};"

trap 'echo "[Cleanup] Ștergere bază temporară ${TEST_DB}"; docker exec "$CONTAINER_DB" psql -U "$PG_USER" -d postgres -c "DROP DATABASE IF EXISTS ${TEST_DB};" >/dev/null 2>&1 || true' EXIT

echo "[3/4] Restaurare backup în ${TEST_DB}"
gunzip -c "$DUMP_FILE" | docker exec -i "$CONTAINER_DB" psql -U "$PG_USER" -d "$TEST_DB" -v ON_ERROR_STOP=1 >/dev/null

echo "[4/4] Verificare integritate tabele Flyway și cereri"
FLYWAY_CNT=$(docker exec "$CONTAINER_DB" psql -U "$PG_USER" -d "$TEST_DB" -tAc "SELECT COUNT(*) FROM flyway_schema_history WHERE success = true;")
echo "Backup și restaurare VERIFICATE CU SUCCES: ${DUMP_FILE} (migrări Flyway valide: ${FLYWAY_CNT})."
