#!/usr/bin/env bash
# Respaldo de la base de datos de Prestape (política en docs/plan-mantenimiento.md).
#
#   scripts/backup-db.sh [archivo.env]
#
# - pg_dump en formato custom comprimido (sólo el esquema de la aplicación).
# - Valida cada respaldo con `pg_restore --list` y guarda su hash SHA-256.
# - Archivos con permisos 600 (contienen datos personales).
# - Borra los respaldos con más de BACKUP_RETENTION_DAYS días.
# - Si BACKUP_PASSPHRASE está definida, cifra el respaldo con AES-256 (para copias fuera del servidor).
#
# Variables (desde el entorno o desde el archivo .env indicado; ver deploy/backup.env.example):
#   DB_URL                  URL de la base, JDBC (jdbc:postgresql://...) o libpq (postgresql://...)   [obligatoria]
#   DB_USER / DB_PASSWORD   credenciales                                                          [obligatorias]
#   BACKUP_DIR              carpeta de destino               (por defecto /var/backups/prestape)
#   BACKUP_RETENTION_DAYS   días que se conservan            (por defecto 30)
#   BACKUP_SCHEMA           esquema a respaldar              (por defecto public)
#   BACKUP_PASSPHRASE       si se define, el archivo final es .dump.enc
#
# Salida: imprime en la última línea la ruta del respaldo generado.

set -Eeuo pipefail

log() { printf '%s [backup] %s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$*" >&2; }
fail() { log "ERROR: $*"; exit 1; }

if [[ $# -ge 1 ]]; then
    [[ -r "$1" ]] || fail "No se puede leer el archivo de entorno: $1"
    set -a
    # shellcheck disable=SC1090
    source "$1"
    set +a
fi

: "${DB_URL:?Falta DB_URL}"
: "${DB_USER:?Falta DB_USER}"
: "${DB_PASSWORD:?Falta DB_PASSWORD}"
BACKUP_DIR="${BACKUP_DIR:-/var/backups/prestape}"
BACKUP_RETENTION_DAYS="${BACKUP_RETENTION_DAYS:-30}"
BACKUP_SCHEMA="${BACKUP_SCHEMA:-public}"

for cmd in pg_dump pg_restore sha256sum; do
    command -v "$cmd" >/dev/null || fail "No se encontró '$cmd' en el PATH"
done
[[ "$BACKUP_RETENTION_DAYS" =~ ^[0-9]+$ ]] || fail "BACKUP_RETENTION_DAYS debe ser un número"

# La API usa la URL JDBC; libpq acepta la misma URL sin el prefijo "jdbc:".
CONN="${DB_URL#jdbc:}"
export PGUSER="$DB_USER" PGPASSWORD="$DB_PASSWORD"

umask 077
mkdir -p "$BACKUP_DIR"
chmod 700 "$BACKUP_DIR"

STAMP="$(date '+%Y%m%d-%H%M%S')"
NAME="prestape-${STAMP}.dump"
TMP="${BACKUP_DIR}/${NAME}.partial"
trap 'rm -f "$TMP" "$TMP.enc"' EXIT

log "Iniciando respaldo del esquema '${BACKUP_SCHEMA}' en ${BACKUP_DIR}"
pg_dump --format=custom --compress=9 --no-owner --no-privileges \
        --schema="$BACKUP_SCHEMA" --file="$TMP" "$CONN"

# Un respaldo que pg_restore no puede leer no sirve: se descarta.
pg_restore --list "$TMP" >/dev/null || fail "El respaldo no es válido (pg_restore --list falló)"
TABLES="$(pg_restore --list "$TMP" | grep -c ' TABLE DATA ' || true)"

FINAL="${BACKUP_DIR}/${NAME}"
if [[ -n "${BACKUP_PASSPHRASE:-}" ]]; then
    command -v openssl >/dev/null || fail "No se encontró 'openssl' para cifrar"
    openssl enc -aes-256-cbc -pbkdf2 -iter 200000 -salt \
        -in "$TMP" -out "$TMP.enc" -pass env:BACKUP_PASSPHRASE
    FINAL="${FINAL}.enc"
    mv "$TMP.enc" "$FINAL"
    rm -f "$TMP"
else
    mv "$TMP" "$FINAL"
fi
chmod 600 "$FINAL"

(cd "$BACKUP_DIR" && sha256sum "$(basename "$FINAL")" > "$(basename "$FINAL").sha256")
chmod 600 "${FINAL}.sha256"

SIZE="$(du -h "$FINAL" | cut -f1)"
log "Respaldo correcto: $(basename "$FINAL") (${SIZE}, ${TABLES} tablas con datos)"

# Retención: se borran respaldos (y sus hashes) más antiguos que el límite.
DELETED="$(find "$BACKUP_DIR" -maxdepth 1 -type f -name 'prestape-*.dump*' \
           -mtime +"$BACKUP_RETENTION_DAYS" -print -delete | wc -l)"
log "Retención de ${BACKUP_RETENTION_DAYS} días: ${DELETED} archivo(s) antiguo(s) eliminados"

echo "$FINAL"
