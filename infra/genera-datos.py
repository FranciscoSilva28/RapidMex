#!/usr/bin/env python3
"""Adapta el dataset sintético de la Práctica 09 a los esquemas de RapidMex.
Escribe infra/mongo/datos/*.json y infra/neo4j/02-datos.cypher. Uso: genera-datos.py [carpeta de datos de la P09]"""
import json, sys, pathlib
P9 = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "/unam/bdn/practicas/09/datos")
AQUI = pathlib.Path(__file__).resolve().parent
N_PEDIDOS = 40  # historial inicial: pedidos entregados
lee = lambda n: json.loads((P9 / f"{n}.json").read_text())
cli = lambda i: i.replace("USR-", "CLI-")
dbl = lambda x: {"$numberDouble": str(float(x))}

clientes = [{"_id": cli(c["_id"]), "nombre": c["nombre"], "telefono": c["telefono"],
             "direcciones": [{"etiqueta": d["etiqueta"], "direccion": d["direccion"],
                              "latitud": dbl(d["latitud"]), "longitud": dbl(d["longitud"])}
                             for d in c["direcciones_guardadas"]]} for c in lee("clientes")]
repartidores = [{"_id": r["_id"], "nombre": r["nombre"], "vehiculo": r["vehiculo"], "disponible": True}
                for r in lee("repartidores")]
restaurantes, plat = [], {}
for r in lee("restaurantes"):
    for i, m in enumerate(r["menu"], 1):
        m = r["menu"][i - 1] = {"platillo_id": f"PLA-{r['_id'][-4:]}-{i:02}", **m}
        plat[r["_id"], m["nombre"]] = m["platillo_id"]
    restaurantes.append(r)
pedidos = []
for p in lee("pedidos"):
    if p["estado"] != "entregado" or len(pedidos) == N_PEDIDOS: continue
    rid = p["restaurante"]["restaurante_id"]
    pedidos.append({"_id": p["_id"], "estado": "entregado", "fecha_creacion": p["fecha_creacion"],
        "cliente": {"cliente_id": cli(p["cliente"]["cliente_id"]), "nombre": p["cliente"]["nombre"]},
        "restaurante": {"restaurante_id": rid, "nombre": p["restaurante"]["nombre"]},
        "repartidor_id": p["repartidor_id"],
        "productos": [{"platillo_id": plat[rid, x["nombre"]], **x} for x in p["productos"]],
        "totales": p["totales"],
        "pago": {"monto": p["totales"]["total"], "estado": "aprobado", "fecha": p["fecha_creacion"]}})

for n, d in dict(clientes=clientes, repartidores=repartidores, restaurantes=restaurantes, pedidos=pedidos).items():
    (AQUI / f"mongo/datos/{n}.json").write_text(json.dumps(d, ensure_ascii=False, indent=1))

def cy(v):  # literal de Cypher
    if isinstance(v, dict): return "{" + ", ".join(f"{k}: {cy(x)}" for k, x in v.items()) + "}"
    if isinstance(v, list): return "[\n  " + ",\n  ".join(cy(x) for x in v) + "\n]"
    return json.dumps(v, ensure_ascii=False)
menus = [{"rid": r["_id"], "rest": r["nombre"], "pid": m["platillo_id"], "nombre": m["nombre"]} for r in restaurantes for m in r["menu"]]
compras = [{"cid": p["cliente"]["cliente_id"], "cliente": p["cliente"]["nombre"], "ped": p["_id"], "fecha": p["fecha_creacion"]["$date"],
            "pid": x["platillo_id"], "cantidad": x["cantidad"]} for p in pedidos for x in p["productos"]]
(AQUI / "neo4j/02-datos.cypher").write_text(f"""// Generado por infra/genera-datos.py: menús e historial de compras (los mismos pedidos que en MongoDB)
UNWIND {cy(menus)} AS f
MERGE (r:Restaurante {{restaurante_id: f.rid}}) SET r.nombre = f.rest
MERGE (p:Platillo {{platillo_id: f.pid}}) SET p.nombre = f.nombre
MERGE (r)-[:OFRECE]->(p);

UNWIND {cy(compras)} AS f
MERGE (c:Cliente {{cliente_id: f.cid}}) SET c.nombre = f.cliente
MERGE (o:Pedido {{pedido_id: f.ped}}) SET o.fecha = datetime(f.fecha)
MERGE (p:Platillo {{platillo_id: f.pid}})
MERGE (c)-[:REALIZO]->(o)
MERGE (o)-[i:INCLUYE]->(p) SET i.cantidad = f.cantidad;
""")
print(f"{len(clientes)} clientes, {len(repartidores)} repartidores, {len(restaurantes)} restaurantes, {len(plat)} platillos, {len(pedidos)} pedidos, {len(compras)} productos comprados")
