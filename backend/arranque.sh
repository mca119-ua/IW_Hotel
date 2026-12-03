#!/bin/sh
# Arranque de la API en el contenedor.
# Render da la base de datos como DATABASE_URL (postgresql://usuario:clave@host:puerto/bd), pero el driver
# de Java necesita una URL JDBC y el usuario y la clave por separado: se convierte aqui.
# Si ya se definen DB_URL, DB_USER y DB_PASSWORD (otro hosting), se usan tal cual.
set -e

if [ -n "$DATABASE_URL" ] && [ -z "$DB_URL" ]; then
    resto="${DATABASE_URL#*://}"          # usuario:clave@host:puerto/bd
    credenciales="${resto%%@*}"           # usuario:clave
    export DB_USER="${DB_USER:-${credenciales%%:*}}"
    export DB_PASSWORD="${DB_PASSWORD:-${credenciales#*:}}"
    export DB_URL="jdbc:postgresql://${resto#*@}"
fi

exec java $JAVA_OPTS -jar /app/app.jar
