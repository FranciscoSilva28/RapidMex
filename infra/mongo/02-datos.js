// RapidMex: carga los datos de prueba generados por infra/genera-datos.py
const fs = require("fs")
for (const c of ["clientes", "repartidores", "restaurantes", "pedidos"]) {
  const docs = EJSON.parse(fs.readFileSync(`/docker-entrypoint-initdb.d/datos/${c}.json`, "utf8"))
  print(c, Object.keys(db.getSiblingDB("rapidmex")[c].insertMany(docs).insertedIds).length)
}
