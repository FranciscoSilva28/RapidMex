#!/usr/bin/env bash
# Restablece la contraseña de una cuenta de RapidMex (colección usuarios de MongoDB).
# Uso: infra/cambia-contrasena.sh <correo>
# La contraseña se pide sin mostrarla y no se pasa como argumento (no queda en el historial).
# Se guarda como hash BCrypt ($2a$, costo 10), el mismo formato que usa BCryptPasswordEncoder.
set -euo pipefail

correo="${1:?Uso: $0 <correo>}"
# La copia en ~/Desktop no tiene .env (a propósito): en ese caso se usa el de la carpeta del proyecto.
cd "$(dirname "$0")/.."
[ -f .env ] || cd /unam/bdn/BDNProyFInal
[ -f .env ] || { echo "No encuentro .env en $(pwd)" >&2; exit 1; }
set -a; . ./.env; set +a

read -rsp "Nueva contraseña para $correo: " c1; echo
read -rsp "Repítela: " c2; echo
[ "$c1" = "$c2" ] || { echo "No coinciden; no se cambió nada." >&2; exit 1; }
# Mismo límite que el formulario de registro (FormRegistro: 8 a 72; BCrypt ignora lo que pasa de 72 bytes).
[ ${#c1} -ge 8 ] && [ ${#c1} -le 72 ] || { echo "Debe tener entre 8 y 72 caracteres; no se cambió nada." >&2; exit 1; }

hash=$(printf '%s' "$c1" | python3 -c 'import sys, bcrypt; print(bcrypt.hashpw(sys.stdin.buffer.read(), bcrypt.gensalt(rounds=10, prefix=b"2a")).decode())')
unset c1 c2

docker exec -e P="$MONGO_ADMIN_PASSWORD" -e H="$hash" -e C="$correo" c-rmx-mongo sh -c \
  'mongosh -u rmx_admin -p "$P" --authenticationDatabase admin --quiet --eval "
    const r = db.getSiblingDB(\"rapidmex\").usuarios.updateOne({correo: process.env.C}, {\$set: {hash_contrasena: process.env.H}});
    print(r.matchedCount === 1 ? \"Contraseña actualizada para \" + process.env.C : \"No existe una cuenta con ese correo\");"'
