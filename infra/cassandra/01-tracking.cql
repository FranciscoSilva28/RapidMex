-- RapidMex: seguimiento de pedidos (ms-tracking). Un nodo, por eso replication_factor = 1.
CREATE KEYSPACE IF NOT EXISTS tracking
  WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1};

-- ¿Dónde está mi pedido? La posición más reciente es la primera fila. Se borran a los 30 días.
CREATE TABLE IF NOT EXISTS tracking.posiciones_por_pedido (
  pedido_id     text,
  instante      timestamp,
  repartidor_id text,
  latitud       double,
  longitud      double,
  PRIMARY KEY ((pedido_id), instante)
) WITH CLUSTERING ORDER BY (instante DESC)
  AND default_time_to_live = 2592000;

-- ¿Por qué estados pasó el pedido? El estado es parte de la llave para no perder
-- un cambio si dos ocurren en el mismo milisegundo.
CREATE TABLE IF NOT EXISTS tracking.estados_por_pedido (
  pedido_id     text,
  instante      timestamp,
  estado        text,
  repartidor_id text,
  PRIMARY KEY ((pedido_id), instante, estado)
) WITH CLUSTERING ORDER BY (instante DESC, estado ASC);
