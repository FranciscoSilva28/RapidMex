// RapidMex: colecciones, validadores e índices (app-principal)
// restaurantes y pedidos parten de los validadores de la Práctica 09.
const rmx = db.getSiblingDB("rapidmex")
const texto = { bsonType: "string", minLength: 1 }
const dinero = { bsonType: ["int", "double", "decimal"], minimum: 0 }
const crea = (nombre, required, properties) => rmx.createCollection(nombre, {
  validator: { $jsonSchema: { bsonType: "object", required, properties } },
  validationLevel: "strict", validationAction: "error"
})

crea("usuarios", ["_id", "correo", "hash_contrasena", "rol", "perfil_id", "activo"], {
  correo: { bsonType: "string", pattern: "^[^@ ]+@[^@ ]+$" },
  hash_contrasena: texto,
  rol: { enum: ["cliente", "repartidor"] },
  perfil_id: texto,
  activo: { bsonType: "bool" }
})

crea("clientes", ["_id", "nombre", "direcciones"], {
  nombre: texto,
  telefono: { bsonType: "string" },
  direcciones: { bsonType: "array", items: {
    bsonType: "object", required: ["etiqueta", "direccion", "latitud", "longitud"],
    properties: {
      etiqueta: texto, direccion: texto,
      latitud: { bsonType: "double" }, longitud: { bsonType: "double" }
    }
  } }
})

crea("repartidores", ["_id", "nombre", "vehiculo", "disponible"], {
  nombre: texto,
  vehiculo: { bsonType: "object", required: ["tipo"], properties: { tipo: texto, placa: { bsonType: ["string", "null"] } } },
  disponible: { bsonType: "bool" }
})

crea("restaurantes", ["_id", "nombre", "categoria", "menu", "activo"], {
  nombre: texto,
  activo: { bsonType: "bool" },
  calificacion: { bsonType: ["int", "double"], minimum: 0, maximum: 5 },
  categoria: { bsonType: "object", required: ["clave", "nombre"], properties: { clave: texto, nombre: texto } },
  menu: { bsonType: "array", minItems: 1, items: {
    bsonType: "object", required: ["platillo_id", "nombre", "precio", "disponible"],
    properties: { platillo_id: texto, nombre: texto, precio: dinero, disponible: { bsonType: "bool" } }
  } }
})

crea("pedidos", ["_id", "estado", "fecha_creacion", "cliente", "restaurante", "productos", "totales"], {
  estado: { enum: ["creado", "aceptado", "en_preparacion", "en_camino", "entregado", "cancelado", "fallido"] },
  fecha_creacion: { bsonType: "date" },
  cliente: { bsonType: "object", required: ["cliente_id", "nombre"], properties: { cliente_id: texto, nombre: texto } },
  restaurante: { bsonType: "object", required: ["restaurante_id", "nombre"], properties: { restaurante_id: texto, nombre: texto } },
  repartidor_id: { bsonType: ["string", "null"] },
  productos: { bsonType: "array", minItems: 1, items: {
    bsonType: "object", required: ["platillo_id", "nombre", "cantidad", "precio_unitario"],
    properties: { platillo_id: texto, nombre: texto, cantidad: { bsonType: "int", minimum: 1 }, precio_unitario: dinero }
  } },
  totales: { bsonType: "object", required: ["subtotal", "costo_envio", "total"],
    properties: { subtotal: dinero, costo_envio: dinero, total: dinero } },
  pago: { bsonType: "object", required: ["monto", "estado", "fecha"],
    properties: { monto: dinero, estado: { enum: ["aprobado", "rechazado"] }, fecha: { bsonType: "date" } } },
  evento: { bsonType: "object", required: ["evento_id", "tipo", "fecha", "publicado"],
    properties: { evento_id: texto, tipo: texto, fecha: { bsonType: "date" }, publicado: { bsonType: "bool" } } }
})

rmx.usuarios.createIndex({ correo: 1 }, { unique: true })
rmx.usuarios.createIndex({ perfil_id: 1 }, { unique: true })
rmx.repartidores.createIndex({ disponible: 1 })
rmx.restaurantes.createIndex({ activo: 1, "categoria.clave": 1 })
rmx.pedidos.createIndex({ "cliente.cliente_id": 1, fecha_creacion: -1 })
rmx.pedidos.createIndex({ estado: 1, fecha_creacion: 1 })
rmx.pedidos.createIndex({ "evento.fecha": 1 }, { partialFilterExpression: { "evento.publicado": false } })

rmx.createUser({ user: "rapidmex_oper", pwd: process.env.RMX_APP_PASSWORD, roles: [{ role: "readWrite", db: "rapidmex" }] })
