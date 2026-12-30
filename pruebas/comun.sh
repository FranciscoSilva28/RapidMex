# Funciones comunes de las pruebas de RapidMex (se incluye con: source pruebas/comun.sh)
# @Autor: Silva Castro Francisco Javier
cd "$(dirname "${BASH_SOURCE[0]}")/.." || exit 1
set -a; source .env; set +a
B=http://localhost:8080
fallas=0
CJ=$(mktemp); trap 'rm -f "$CJ"' EXIT
ok() { if [ "$2" = "$3" ]; then echo "OK    $1: $2"; else echo "FALLA $1: se obtuvo '$2', se esperaba '$3'"; fallas=$((fallas+1)); fi; }
mongo() { docker exec -i c-rmx-mongo sh -c 'mongosh --quiet "mongodb://rapidmex_oper:$RMX_APP_PASSWORD@mongo:27017/rapidmex" --eval "$0"' "$1"; }
redis() { docker exec c-rmx-redis redis-cli "$@"; }
cql() { docker exec c-rmx-cassandra cqlsh cassandra -e "$1"; }
cypher() { docker exec c-rmx-neo4j sh -c 'cypher-shell -a bolt://neo4j:7687 -u neo4j -p "$RMX_NEO4J_PASSWORD" --format plain "$0"' "$1" | tail -n +2; }
csrf() { grep -o 'name="_csrf" value="[^"]*"' | head -1 | sed 's/.*value="//;s/"//'; }
web() { curl -s -c "$CJ" -b "$CJ" "$@"; }
paso() { echo; echo "== $*"; }
# iniciar_sesion correo
iniciar_sesion() {
  local t; t=$(web $B/login | csrf)
  web -o /dev/null -w '%{redirect_url}' --data-urlencode "correo=$1" --data-urlencode "contrasena=$DEMO_PASSWORD" -d "_csrf=$t" $B/login
}
# comprar platillo cantidad [platillo cantidad ...] -> imprime el id del pedido
comprar() {
  local t
  while [ $# -ge 2 ]; do
    local rest="REST-$(echo "$1" | cut -d- -f2)"
    t=$(web $B/restaurantes/$rest | csrf)
    web -o /dev/null -d "platilloId=$1&cantidad=$2&_csrf=$t" $B/carrito/agregar
    shift 2
  done
  t=$(web $B/carrito | csrf)
  web -o /dev/null -w '%{redirect_url}' -d "direccion=casa&tarjeta=4111111111111111&_csrf=$t" $B/pedidos | sed 's#.*/pedidos/##'
}
estado_web() { web "$B/pedidos/$1/seguimiento" | python3 -c 'import json,sys; print(json.load(sys.stdin)["estado"])'; }
# esperar_estado pedido estado segundos
esperar_estado() {
  local i e
  for i in $(seq 1 "$3"); do e=$(estado_web "$1"); [ "$e" = "$2" ] && break; sleep 1; done
  echo "$e"
}
lag() { redis XINFO GROUPS eventos:pedidos | awk -v g="$1" '$0==g{f=1} f&&$0=="pending"{getline; p=$0} f&&$0=="lag"{getline; print p"/"$0; exit}'; }
