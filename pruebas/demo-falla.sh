#!/bin/bash
# Demostración de tolerancia a fallas (sección "Consistencia y tolerancia a fallas" del documento).
#  Parte 1: con ms-recomendaciones apagada la venta sigue; al encenderla procesa el evento pendiente.
#  Parte 2: si ms-tracking se detiene a mitad del recorrido, al volver lo termina sin duplicar estados.
# Uso: pruebas/demo-falla.sh
# @Autor: Silva Castro Francisco Javier
source "$(dirname "$0")/comun.sh"
esperar_sano() { local i; for i in $(seq 1 60); do [ "$(docker inspect -f '{{.State.Health.Status}}' "$1")" = healthy ] && return; sleep 2; done; }
date '+Fecha: %F %T'

echo; echo "################ Parte 1: ms-recomendaciones apagada ################"
paso "1. Se apaga ms-recomendaciones"
docker stop c-rmx-ms-recomendaciones >/dev/null
ok "estado del contenedor" "$(docker inspect -f '{{.State.Status}}' c-rmx-ms-recomendaciones)" "exited"

paso "2. Se hace un pedido: debe completarse con normalidad"
iniciar_sesion laura.perez@rapidmex.mx >/dev/null
ok "la página de inicio avisa" "$(web $B/ | grep -c 'recomendaciones no están disponibles')" "1"
PED=$(comprar PLA-0006-01 2 PLA-0006-04 1)
echo "      pedido: $PED"
ok "pedido aceptado y pagado" "$(mongo "const p=db.pedidos.findOne({_id:'$PED'}); print(p.estado+' '+p.pago.estado)")" "aceptado aprobado"

paso "3. El evento sigue en Redis sin procesar por ms-recomendaciones"
sleep 2
echo "      XINFO GROUPS (pendientes/lag):"
for g in app-principal ms-tracking ms-recomendaciones; do echo "        $g: $(lag $g)"; done
ok "lag de ms-recomendaciones" "$(lag ms-recomendaciones)" "0/1"
ok "la compra aún no está en Neo4j" "$(cypher "MATCH (o:Pedido {pedido_id:'$PED'}) RETURN count(o)")" "0"

paso "4. Se enciende ms-recomendaciones: procesa el evento y la compra aparece en Neo4j"
docker start c-rmx-ms-recomendaciones >/dev/null; esperar_sano c-rmx-ms-recomendaciones; sleep 3
docker logs --since 2m c-rmx-ms-recomendaciones 2>&1 | grep -E "$PED" | sed 's/^.*\] //' | sed 's/^/      log: /'
ok "lag de ms-recomendaciones" "$(lag ms-recomendaciones)" "0/0"
ok "compra en Neo4j" "$(cypher "MATCH (:Cliente {cliente_id:'CLI-0003'})-[:REALIZO]->(:Pedido {pedido_id:'$PED'})-[i:INCLUYE]->(p:Platillo) RETURN count(i)")" "2"
ok "el pedido se entregó de todos modos" "$(esperar_estado $PED entregado 90)" "entregado"

echo; echo "################ Parte 2: ms-tracking se detiene a mitad del recorrido ################"
paso "1. Pedido nuevo; se detiene ms-tracking cuando ya va en camino"
PED2=$(comprar PLA-0008-01 1 PLA-0008-04 1)
echo "      pedido: $PED2"
for i in $(seq 1 30); do cql "SELECT estado FROM tracking.estados_por_pedido WHERE pedido_id='$PED2'" | grep -q en_camino && break; sleep 1; done
sleep 4
docker stop c-rmx-ms-tracking >/dev/null
N1=$(cql "SELECT COUNT(*) FROM tracking.posiciones_por_pedido WHERE pedido_id='$PED2'" | sed -n 4p | tr -d ' ')
echo "      posiciones guardadas antes de detenerse: $N1"
ok "el evento queda pendiente (sin XACK)" "$(redis XPENDING eventos:pedidos ms-tracking | head -1)" "1"
ok "el pedido sigue aceptado" "$(estado_web $PED2)" "aceptado"
ok "la web avisa que no hay seguimiento" "$(web $B/pedidos/$PED2/seguimiento | python3 -c 'import json,sys; print(json.load(sys.stdin)["tracking_disponible"])')" "False"

paso "2. Se enciende ms-tracking: retoma el evento pendiente y termina la entrega"
docker start c-rmx-ms-tracking >/dev/null; esperar_sano c-rmx-ms-tracking
docker logs --since 1m c-rmx-ms-tracking 2>&1 | grep -E "$PED2: se reanuda" | sed 's/^.*\] //' | sed 's/^/      log: /'
ok "estado en la web" "$(esperar_estado $PED2 entregado 90)" "entregado"
ok "cada estado una sola vez" "$(cql "SELECT estado FROM tracking.estados_por_pedido WHERE pedido_id='$PED2'" | grep -E '^\s+[a-z_]+$' | sort | uniq -c | awk '{print $1}' | sort -u | tr -d '\n')" "1"
ok "número de estados" "$(cql "SELECT COUNT(*) FROM tracking.estados_por_pedido WHERE pedido_id='$PED2'" | sed -n 4p | tr -d ' ')" "4"
ok "pendientes de ms-tracking" "$(redis XPENDING eventos:pedidos ms-tracking | head -1)" "0"

echo; [ $fallas -eq 0 ] && echo "RESULTADO: todas las comprobaciones pasaron" || echo "RESULTADO: $fallas comprobaciones fallaron"
exit $fallas
