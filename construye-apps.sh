#!/usr/bin/env bash
# Compila las aplicaciones de RapidMex (con pruebas unitarias) y reconstruye sus imágenes Docker.
# Uso: ./construye-apps.sh && docker compose up -d
# @Autor: Silva Castro Francisco Javier
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME=${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk-amd64}
./gradlew -q clean bootJar
docker compose build app-principal ms-tracking ms-recomendaciones
