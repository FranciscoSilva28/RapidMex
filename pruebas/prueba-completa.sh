#!/bin/bash
# Prueba de punta a punta: un cliente compra desde la interfaz web y el pedido recorre las tres
# aplicaciones y las cuatro bases. Requiere el sistema completo arriba (docker compose up -d).
# Uso: pruebas/prueba-completa.sh
# @Autor: Silva Castro Francisco Javier
source "$(dirname "$0")/comun.sh"
CLIENTE=CLI-0002; CORREO=carlos.mendoza@rapidmex.mx
date '+Fecha: %F %T'
paso "Contenedores"
for c in mongo redis cassandra neo4j app-principal ms-tracking ms-recomendaciones; do
  ok "c-rmx-$c" "$(docker inspect -f '{{.State.Health.Status}}' c-rmx-$c)" "healthy"
done

paso "1. Inicio de sesión (MongoDB valida, Redis guarda la sesión)"
ok "redirige al inicio" "$(iniciar_sesion $CORREO)" "$B/"
SES=$(grep RMXSESION "$CJ" | awk '{print $7}' | base64 -d 2>/dev/null)
ok "sesión en Redis" "$(redis EXISTS rapidmex:sessions:$SES)" "1"
ok "la sesión vence (TTL <= 1800 s)" "$([ "$(redis TTL rapidmex:sessions:$SES)" -le 1800 ] && echo si)" "si"
ok "hash BCrypt en MongoDB" "$(mongo "print(db.usuarios.findOne({correo:'$CORREO'}).hash_contrasena.slice(0,4))")" '$2a$'

paso "2. Menú (caché en Redis)"
redis DEL menu:REST-0007 >/dev/null
ok "menú de REST-0007" "$(web $B/restaurantes/REST-0007 | grep -c 'Kebab de cordero')" "1"
ok "copia en menu:REST-0007" "$(redis EXISTS menu:REST-0007)" "1"
ok "la caché vence (TTL <= 600 s)" "$([ "$(redis TTL menu:REST-0007)" -le 600 ] && echo si)" "si"

paso "3-6. Carrito, pedido y cobro"
PED=$(comprar PLA-0007-01 2 PLA-0007-02 1)
echo "      pedido: $PED"
ok "pedido aceptado" "$(mongo "print(db.pedidos.findOne({_id:'$PED'}).estado)")" "aceptado"
ok "pago aprobado embebido" "$(mongo "const p=db.pedidos.findOne({_id:'$PED'}); print(p.pago.estado+' '+(p.pago.monto==p.totales.total))")" "aprobado true"
ok "evento publicado (outbox)" "$(mongo "print(db.pedidos.findOne({_id:'$PED'}).evento.publicado)")" "true"
ok "carrito borrado de Redis" "$(redis EXISTS carrito:$CLIENTE)" "0"
ok "pedido.aceptado en el stream" "$(redis XRANGE eventos:pedidos - + | grep -x -B4 "$PED" | grep -c -x pedido.aceptado)" "1"

paso "7. ms-recomendaciones registra la compra en Neo4j"
sleep 2
ok "compra en el grafo" "$(cypher "MATCH (:Cliente {cliente_id:'$CLIENTE'})-[:REALIZO]->(o:Pedido {pedido_id:'$PED'})-[i:INCLUYE]->() RETURN count(i)")" "2"
ok "sugerencias por REST" "$(curl -s localhost:8082/api/clientes/$CLIENTE/sugerencias | python3 -c 'import json,sys; d=json.load(sys.stdin); print(len(d)>0, d[0]["motivo"])')" "True similares"
ok "sugerencias en la página de inicio" "$(web $B/ | grep -c 'class="sugerencia"' | awk '{print ($1>0)}')" "1"

paso "8. ms-tracking simula el recorrido (Cassandra)"
sleep 12
ok "posición disponible en la web" "$(web $B/pedidos/$PED/seguimiento | python3 -c 'import json,sys; d=json.load(sys.stdin); print(d["tracking_disponible"], d["posicion"] is not None)')" "True True"
echo "      esperando la entrega (unos 45 s)..."

paso "9. pedido.entregado actualiza MongoDB"
ok "estado en la web" "$(esperar_estado $PED entregado 90)" "entregado"
ok "fecha_entrega en MongoDB" "$(mongo "print(db.pedidos.findOne({_id:'$PED'}).fecha_entrega instanceof Date)")" "true"
REP=$(mongo "print(db.pedidos.findOne({_id:'$PED'}).repartidor_id)")
ok "repartidor $REP libre otra vez" "$(mongo "print(db.repartidores.findOne({_id:'$REP'}).disponible)")" "true"
ok "estados en Cassandra" "$(cql "SELECT estado FROM tracking.estados_por_pedido WHERE pedido_id='$PED'" | grep -E '^\s+(aceptado|en_preparacion|en_camino|entregado)$' | sort | tr -d ' ' | tr '\n' ' ')" "aceptado en_camino en_preparacion entregado "
ok "posiciones en Cassandra" "$(cql "SELECT COUNT(*) FROM tracking.posiciones_por_pedido WHERE pedido_id='$PED'" | sed -n 4p | tr -d ' ')" "16"
ok "TTL de las posiciones (30 días)" "$(cql "SELECT TTL(latitud) FROM tracking.posiciones_por_pedido WHERE pedido_id='$PED' LIMIT 1" | sed -n 4p | tr -d ' ' | awk '{print ($1>2591000 && $1<=2592000)}')" "1"

paso "Grupos de consumidores (pendientes/lag)"
for g in app-principal ms-tracking ms-recomendaciones; do ok "$g" "$(lag $g)" "0/0"; done

echo; [ $fallas -eq 0 ] && echo "RESULTADO: todas las comprobaciones pasaron" || echo "RESULTADO: $fallas comprobaciones fallaron"
exit $fallas
