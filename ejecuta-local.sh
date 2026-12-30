#!/usr/bin/env bash
# Ejecuta una aplicación de RapidMex en el host (fuera de Docker) con las contraseñas de .env.
# Uso: ./ejecuta-local.sh app-principal      (las bases deben estar arriba: docker compose up -d)
# @Autor: Silva Castro Francisco Javier
set -euo pipefail
cd "$(dirname "$0")"
APP=${1:?indica la aplicación, por ejemplo app-principal}
set -a; source .env; set +a
export JAVA_HOME=${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk-amd64}
exec ./gradlew -q ":$APP:bootRun"
