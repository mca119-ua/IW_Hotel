#!/bin/sh
# Arranque de la API en el contenedor.
# En Render se definen DB_URL, DB_USER y DB_PASSWORD (la base de datos esta en Neon) y se usan tal cual.
# Si solo hay DATABASE_URL (postgresql://usuario:clave@host:puerto/bd), se convierte aqui: el driver
# de Java necesita una URL JDBC y el usuario y la clave por separado.
set -e

if [ -n "$DATABASE_URL" ] && [ -z "$DB_URL" ]; then
    resto="${DATABASE_URL#*://}"          # usuario:clave@host:puerto/bd
    credenciales="${resto%%@*}"           # usuario:clave
    export DB_USER="${DB_USER:-${credenciales%%:*}}"
    export DB_PASSWORD="${DB_PASSWORD:-${credenciales#*:}}"
    export DB_URL="jdbc:postgresql://${resto#*@}"
fi

exec java $JAVA_OPTS -jar /app/app.jar
