#!/bin/bash
# Recorre un pedido por las cuatro bases y comprueba validadores, índices y duplicados.
# Usa solo identificadores PRUEBA y los borra al terminar. Uso: infra/prueba-esquemas.sh
cd "$(dirname "$0")/.." || exit 1
fallas=0
ok() { if [ "$2" = "$3" ]; then echo "OK    $1: $2"; else echo "FALLA $1: se obtuvo '$2', se esperaba '$3'"; fallas=$((fallas+1)); fi; }
mongo() { docker exec -i c-rmx-mongo sh -c 'mongosh --quiet "mongodb://rapidmex_oper:$RMX_APP_PASSWORD@mongo:27017/rapidmex" --eval "$0"' "$1"; }
redis() { docker exec c-rmx-redis redis-cli "$@"; }
cql() { docker exec c-rmx-cassandra cqlsh cassandra -e "$1"; }
cypher() { docker exec c-rmx-neo4j sh -c 'cypher-shell -a bolt://neo4j:7687 -u neo4j -p "$RMX_NEO4J_PASSWORD" --format plain "$0"' "$1" | tail -n +2; }
limpia() {
  mongo 'db.pedidos.deleteOne({_id:"PED-PRUEBA"}); db.usuarios.deleteMany({_id:/^PRUEBA/})' >/dev/null
  redis DEL prueba:eventos prueba:carrito >/dev/null
  cql "DELETE FROM tracking.posiciones_por_pedido WHERE pedido_id='PED-PRUEBA'; DELETE FROM tracking.estados_por_pedido WHERE pedido_id='PED-PRUEBA';"
  cypher 'MATCH (n:Pedido {pedido_id:"PED-PRUEBA"}) DETACH DELETE n' >/dev/null
}
limpia
echo "== MongoDB"
# Se cuentan solo los pedidos de los datos de prueba (PED-2025-*): los que crea la aplicación son PED-2026-*
ok "datos iniciales" "$(mongo 'print([db.clientes.countDocuments({_id:/^CLI-00(0[1-9]|10)$/}),db.repartidores.countDocuments(),db.restaurantes.countDocuments(),db.pedidos.countDocuments({_id:/^PED-2025/})].join(" "))')" "10 10 10 40"
ok "pedido inválido" "$(mongo 'try{db.pedidos.insertOne({_id:"PED-PRUEBA",estado:"pendiente",productos:[]});print("aceptado")}catch(e){print(e.code)}')" "121"
ok "correo repetido" "$(mongo 'const u=i=>({_id:"PRUEBA"+i,correo:"prueba@mail.com",hash_contrasena:"x",rol:"cliente",perfil_id:"PRUEBA"+i,activo:true});db.usuarios.insertOne(u(1));try{db.usuarios.insertOne(u(2));print("aceptado")}catch(e){print(e.code)}')" "11000"
mongo 'db.pedidos.insertOne({_id:"PED-PRUEBA",estado:"creado",fecha_creacion:new Date(),cliente:{cliente_id:"CLI-0001",nombre:"Ana García López"},restaurante:{restaurante_id:"REST-0001",nombre:"Tacos El Güero"},repartidor_id:null,productos:[{platillo_id:"PLA-0001-01",nombre:"Taco de bistec",cantidad:Int32(3),precio_unitario:25}],totales:{subtotal:75,costo_envio:30,total:105}})' >/dev/null
COBRO='const f=new Date();print(db.pedidos.updateOne({_id:"PED-PRUEBA",estado:"creado"},{$set:{estado:"aceptado",repartidor_id:"REP-0001",pago:{monto:105,estado:"aprobado",fecha:f},evento:{evento_id:"EVT-PRUEBA",tipo:"pedido.aceptado",fecha:f,publicado:false}}}).modifiedCount)'
ok "primer cobro" "$(mongo "$COBRO")" "1"
ok "cobro repetido" "$(mongo "$COBRO")" "0"
echo "== Redis"
redis HSET prueba:carrito PLA-0001-01 3 >/dev/null; redis EXPIRE prueba:carrito 3600 >/dev/null
ok "carrito con TTL" "$([ "$(redis TTL prueba:carrito)" -gt 0 ] && echo si)" "si"
for g in ms-tracking ms-recomendaciones; do redis XGROUP CREATE prueba:eventos $g 0 MKSTREAM >/dev/null; done
redis XADD prueba:eventos '*' evento_id EVT-PRUEBA tipo pedido.aceptado pedido_id PED-PRUEBA datos '{}' >/dev/null
ID=$(redis XREADGROUP GROUP ms-tracking c1 COUNT 1 STREAMS prueba:eventos '>' | sed -n 2p)
redis XACK prueba:eventos ms-tracking "$ID" >/dev/null
ok "pendientes de ms-tracking tras XACK" "$(redis XPENDING prueba:eventos ms-tracking | head -1)" "0"
ok "ms-recomendaciones aún lo recibe" "$(redis XREADGROUP GROUP ms-recomendaciones c1 COUNT 1 STREAMS prueba:eventos '>' | sed -n 2p)" "$ID"
ok "AOF activo" "$(redis CONFIG GET appendonly | tail -1)" "yes"
echo "== Cassandra"
cql "INSERT INTO tracking.posiciones_por_pedido (pedido_id,instante,repartidor_id,latitud,longitud) VALUES ('PED-PRUEBA','2026-12-21 20:00:00+0000','REP-0001',19.39,-99.17);
INSERT INTO tracking.posiciones_por_pedido (pedido_id,instante,repartidor_id,latitud,longitud) VALUES ('PED-PRUEBA','2026-12-21 20:00:05+0000','REP-0001',19.40,-99.18);
INSERT INTO tracking.estados_por_pedido (pedido_id,instante,estado,repartidor_id) VALUES ('PED-PRUEBA','2026-12-21 20:00:00+0000','en_camino','REP-0001');
INSERT INTO tracking.estados_por_pedido (pedido_id,instante,estado,repartidor_id) VALUES ('PED-PRUEBA','2026-12-21 20:00:00+0000','entregado','REP-0001');"
ok "última posición" "$(cql "SELECT latitud FROM tracking.posiciones_por_pedido WHERE pedido_id='PED-PRUEBA' LIMIT 1" | sed -n 4p | tr -d ' ')" "19.4"
ok "dos estados en el mismo instante" "$(cql "SELECT COUNT(*) FROM tracking.estados_por_pedido WHERE pedido_id='PED-PRUEBA'" | sed -n 4p | tr -d ' ')" "2"
echo "== Neo4j"
COMPRA='MATCH (c:Cliente {cliente_id:"CLI-0001"}), (p:Platillo {platillo_id:"PLA-0001-01"}) MERGE (o:Pedido {pedido_id:"PED-PRUEBA"}) MERGE (c)-[:REALIZO]->(o) MERGE (o)-[i:INCLUYE]->(p) SET i.cantidad=3'
cypher "$COMPRA" >/dev/null; cypher "$COMPRA" >/dev/null
ok "evento repetido no duplica" "$(cypher 'MATCH (:Cliente)-[r:REALIZO]->(:Pedido {pedido_id:"PED-PRUEBA"})-[i:INCLUYE]->() RETURN count(r)+count(i)')" "2"
ok "restricciones" "$(cypher 'SHOW CONSTRAINTS YIELD name RETURN count(name)')" "4"
echo "Recomendaciones para CLI-0001:"
R=$(cypher 'MATCH (yo:Cliente {cliente_id:"CLI-0001"})-[:REALIZO]->(:Pedido)-[:INCLUYE]->(:Platillo)<-[:INCLUYE]-(:Pedido)<-[:REALIZO]-(otro:Cliente) WHERE otro <> yo WITH DISTINCT yo, otro MATCH (otro)-[:REALIZO]->(:Pedido)-[:INCLUYE]->(s:Platillo)<-[:OFRECE]-(r:Restaurante) WHERE NOT EXISTS { (yo)-[:REALIZO]->(:Pedido)-[:INCLUYE]->(s) } RETURN s.nombre, r.nombre, count(DISTINCT otro) AS clientes ORDER BY clientes DESC, s.nombre LIMIT 5')
echo "$R"
ok "hay recomendaciones" "$([ -n "$R" ] && echo si)" "si"
limpia
echo; [ $fallas = 0 ] && echo "Todas las pruebas pasaron" || echo "$fallas pruebas fallaron"
exit $fallas
