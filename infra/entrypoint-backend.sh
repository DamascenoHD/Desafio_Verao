#!/usr/bin/env sh
set -eu

JAVA_OPTS="${JAVA_OPTS:--XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+UseSerialGC -Duser.timezone=America/Sao_Paulo}"
export JAVA_OPTS

if [ "${LITESTREAM_ENABLED:-false}" != "true" ]; then
    # exec makes the JVM PID 1 so it receives SIGTERM directly.
    exec java ${JAVA_OPTS:-} -jar /app/app.jar
fi

: "${SQLITE_DB_PATH:?SQLITE_DB_PATH deve ser definida quando Litestream está habilitado}"
: "${LITESTREAM_GCS_BUCKET:?LITESTREAM_GCS_BUCKET deve ser definida quando Litestream está habilitado}"

litestream restore \
    -if-db-not-exists \
    -if-replica-exists \
    -config /app/litestream.yml \
    "${SQLITE_DB_PATH}"

exec litestream replicate \
    -config /app/litestream.yml \
    -exec "java ${JAVA_OPTS:-} -jar /app/app.jar"
