// RapidMex: recomendaciones. Cada restricción de unicidad crea también su índice.
CREATE CONSTRAINT cliente_id IF NOT EXISTS FOR (c:Cliente) REQUIRE c.cliente_id IS UNIQUE;
CREATE CONSTRAINT pedido_id IF NOT EXISTS FOR (p:Pedido) REQUIRE p.pedido_id IS UNIQUE;
CREATE CONSTRAINT platillo_id IF NOT EXISTS FOR (p:Platillo) REQUIRE p.platillo_id IS UNIQUE;
CREATE CONSTRAINT restaurante_id IF NOT EXISTS FOR (r:Restaurante) REQUIRE r.restaurante_id IS UNIQUE;
