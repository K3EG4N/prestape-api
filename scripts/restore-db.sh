#!/usr/bin/env bash
# Restauración de un respaldo de Prestape sobre una base VACÍA (política en docs/plan-mantenimiento.md).
#
#   scripts/restore-db.sh <respaldo.dump | respaldo.dump.enc> [archivo.env]
#
# - Verifica el hash SHA-256 si existe el archivo .sha256 junto al respaldo.
# - Descifra los respaldos .enc con BACKUP_PASSPHRASE.
# - Se niega a restaurar sobre una base que ya tiene tablas o sobre la base de producción (DB_URL).
# - Al terminar muestra la última migración Flyway y el número de filas de las tablas principales.
#
# Variables:
#   RESTORE_DB_URL                        base de destino (JDBC o libpq)                     [obligatoria]
#   RESTORE_DB_USER / RESTORE_DB_PASSWORD credenciales del destino (por defecto DB_USER / DB_PASSWORD)
#   DB_URL                                base de producción; si coincide con el destino, se aborta
#   BACKUP_PASSPHRASE                     sólo para respaldos cifrados (.enc)
#
# Uso típico para la prueba mensual: crear una base vacía de prueba, restaurar y revisar los conteos.

set -Eeuo pipefail

log() { printf '%s [restore] %s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$*" >&2; }
fail() { log "ERROR: $*"; exit 1; }

[[ $# -ge 1 ]] || fail "Uso: $0 <respaldo.dump|respaldo.dump.enc> [archivo.env]"
FILE="$1"
[[ -r "$FILE" ]] || fail "No se puede leer el respaldo: $FILE"

if [[ $# -ge 2 ]]; then
    [[ -r "$2" ]] || fail "No se puede leer el archivo de entorno: $2"
    set -a
    # shellcheck disable=SC1090
    source "$2"
    set +a
fi

: "${RESTORE_DB_URL:?Falta RESTORE_DB_URL (base de destino vacía)}"
TARGET="${RESTORE_DB_URL#jdbc:}"
if [[ -n "${DB_URL:-}" && "${DB_URL#jdbc:}" == "$TARGET" ]]; then
    fail "RESTORE_DB_URL apunta a la base de producción (DB_URL). Usa una base vacía de prueba."
fi
export PGUSER="${RESTORE_DB_USER:-${DB_USER:-}}" PGPASSWORD="${RESTORE_DB_PASSWORD:-${DB_PASSWORD:-}}"
[[ -n "$PGUSER" ]] || fail "Falta RESTORE_DB_USER o DB_USER"

for cmd in pg_restore psql sha256sum; do
    command -v "$cmd" >/dev/null || fail "No se encontró '$cmd' en el PATH"
done

# 1. Integridad
if [[ -f "${FILE}.sha256" ]]; then
    (cd "$(dirname "$FILE")" && sha256sum --check --status "$(basename "$FILE").sha256") \
        || fail "El hash SHA-256 no coincide: el respaldo está dañado o fue modificado"
    log "Hash SHA-256 verificado"
else
    log "Aviso: no hay archivo .sha256; se omite la verificación de integridad"
fi

# 2. Descifrado (a un temporal con permisos 600)
umask 077
WORK="$FILE"
TMP=""
LIST="$(mktemp)"
trap 'rm -f "$LIST"; [[ -n "$TMP" ]] && rm -f "$TMP"' EXIT
if [[ "$FILE" == *.enc ]]; then
    : "${BACKUP_PASSPHRASE:?El respaldo está cifrado: falta BACKUP_PASSPHRASE}"
    command -v openssl >/dev/null || fail "No se encontró 'openssl' para descifrar"
    TMP="$(mktemp)"
    openssl enc -d -aes-256-cbc -pbkdf2 -iter 200000 \
        -in "$FILE" -out "$TMP" -pass env:BACKUP_PASSPHRASE || fail "No se pudo descifrar (¿clave incorrecta?)"
    WORK="$TMP"
fi
pg_restore --list "$WORK" >/dev/null || fail "El archivo no es un respaldo válido de pg_dump"

# 3. La base de destino debe estar vacía
EXISTING="$(psql "$TARGET" -At -v ON_ERROR_STOP=1 -c \
    "select count(*) from information_schema.tables where table_schema = 'public'")"
[[ "$EXISTING" == "0" ]] || fail "La base de destino ya tiene ${EXISTING} tablas en 'public'; usa una base vacía"

# 4. Restauración
START=$(date +%s)
log "Restaurando $(basename "$FILE")"
# El esquema "public" ya existe en toda base nueva: se omite su creación (y su comentario).
pg_restore --list "$WORK" | grep -vE ' (SCHEMA|COMMENT) - (SCHEMA )?public ' > "$LIST"
pg_restore --no-owner --no-privileges --exit-on-error --single-transaction \
           --use-list="$LIST" --dbname="$TARGET" "$WORK"
log "Restauración completa en $(( $(date +%s) - START )) s"

# 5. Comprobación
psql "$TARGET" -v ON_ERROR_STOP=1 -c "
select 'flyway: V' || max(version::int) as resultado from flyway_schema_history where success
union all select 'usuarios: '   || count(*) from users
union all select 'equipos: '    || count(*) from equipments
union all select 'prestamos: '  || count(*) from loans;"
