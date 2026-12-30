package mx.unam.fi.rapidmex.recomendaciones;

import mx.unam.fi.rapidmex.eventos.DatosPedidoAceptado;
import mx.unam.fi.rapidmex.eventos.Evento;
import mx.unam.fi.rapidmex.eventos.Eventos;
import org.neo4j.driver.Driver;
import org.neo4j.driver.Record;
import org.neo4j.driver.SessionConfig;
import org.neo4j.driver.Values;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Grafo de compras: (Cliente)-[:REALIZO]->(Pedido)-[:INCLUYE {cantidad}]->(Platillo)<-[:OFRECE]-(Restaurante).
 */
@Service
public class Grafo {

    private static final Logger log = LoggerFactory.getLogger(Grafo.class);

    /** Todo con MERGE: registrar dos veces el mismo evento no duplica nodos ni relaciones. */
    static final String REGISTRA_COMPRA = """
            MERGE (c:Cliente {cliente_id: $cliente_id}) SET c.nombre = $cliente_nombre
            MERGE (r:Restaurante {restaurante_id: $restaurante_id}) SET r.nombre = $restaurante_nombre
            MERGE (o:Pedido {pedido_id: $pedido_id}) ON CREATE SET o.fecha = datetime($fecha)
            MERGE (c)-[:REALIZO]->(o)
            WITH r, o
            UNWIND $productos AS x
            MERGE (p:Platillo {platillo_id: x.platillo_id}) ON CREATE SET p.nombre = x.nombre
            MERGE (r)-[:OFRECE]->(p)
            MERGE (o)-[i:INCLUYE]->(p) SET i.cantidad = x.cantidad
            """;

    /** Consulta del documento técnico: clientes que pidieron lo mismo y lo que ellos pidieron además. */
    static final String SIMILARES = """
            MATCH (yo:Cliente {cliente_id: $cliente_id})-[:REALIZO]->(:Pedido)
                  -[:INCLUYE]->(:Platillo)<-[:INCLUYE]-(:Pedido)<-[:REALIZO]-(otro:Cliente)
            WHERE otro <> yo
            WITH DISTINCT yo, otro
            MATCH (otro)-[:REALIZO]->(:Pedido)-[:INCLUYE]->(s:Platillo)<-[:OFRECE]-(r:Restaurante)
            WHERE NOT EXISTS { (yo)-[:REALIZO]->(:Pedido)-[:INCLUYE]->(s) }
            RETURN s.platillo_id AS platillo_id, s.nombre AS platillo, r.restaurante_id AS restaurante_id,
                   r.nombre AS restaurante, count(DISTINCT otro) AS clientes
            ORDER BY clientes DESC, platillo LIMIT $limite
            """;

    /** Para un cliente sin historial: los platillos que más clientes han pedido. */
    static final String POPULARES = """
            MATCH (c:Cliente)-[:REALIZO]->(:Pedido)-[:INCLUYE]->(s:Platillo)<-[:OFRECE]-(r:Restaurante)
            WHERE NOT EXISTS { (:Cliente {cliente_id: $cliente_id})-[:REALIZO]->(:Pedido)-[:INCLUYE]->(s) }
            RETURN s.platillo_id AS platillo_id, s.nombre AS platillo, r.restaurante_id AS restaurante_id,
                   r.nombre AS restaurante, count(DISTINCT c) AS clientes
            ORDER BY clientes DESC, platillo LIMIT $limite
            """;

    public record Sugerencia(String platilloId, String platillo, String restauranteId, String restaurante,
                             long clientes, String motivo) {
    }

    private final Driver neo4j;

    public Grafo(Driver neo4j) {
        this.neo4j = neo4j;
    }

    public void registrarCompra(Evento evento) {
        if (!Eventos.PEDIDO_ACEPTADO.equals(evento.tipo())) {
            return;
        }
        DatosPedidoAceptado d = evento.datosComo(DatosPedidoAceptado.class);
        List<Map<String, Object>> productos = d.productos().stream().map(p -> Map.<String, Object>of(
                "platillo_id", p.platilloId(), "nombre", p.nombre(), "cantidad", p.cantidad())).toList();
        try (var s = neo4j.session()) {
            s.executeWriteWithoutResult(tx -> tx.run(REGISTRA_COMPRA, Values.parameters(
                    "cliente_id", d.clienteId(), "cliente_nombre", d.clienteNombre(),
                    "restaurante_id", d.restauranteId(), "restaurante_nombre", d.restauranteNombre(),
                    "pedido_id", evento.pedidoId(), "fecha", evento.fecha().toString(), "productos", productos)));
        }
        log.info("Compra {} de {} registrada en Neo4j ({} platillos)", evento.pedidoId(), d.clienteId(), productos.size());
    }

    public List<Sugerencia> sugerencias(String clienteId, int limite) {
        try (var s = neo4j.session(SessionConfig.defaultConfig())) {
            List<Sugerencia> r = s.executeRead(tx -> tx.run(SIMILARES,
                    Values.parameters("cliente_id", clienteId, "limite", limite)).list(f -> sugerencia(f, "similares")));
            if (r.isEmpty()) {
                r = s.executeRead(tx -> tx.run(POPULARES,
                        Values.parameters("cliente_id", clienteId, "limite", limite)).list(f -> sugerencia(f, "populares")));
            }
            return r;
        }
    }

    /** Número de platillos que ha comprado el cliente (para pruebas y la demostración). */
    public long comprasDe(String clienteId) {
        try (var s = neo4j.session()) {
            return s.executeRead(tx -> tx.run("MATCH (:Cliente {cliente_id: $id})-[:REALIZO]->(o:Pedido) RETURN count(o) AS n",
                    Values.parameters("id", clienteId)).single().get("n").asLong());
        }
    }

    private static Sugerencia sugerencia(Record f, String motivo) {
        return new Sugerencia(f.get("platillo_id").asString(), f.get("platillo").asString(),
                f.get("restaurante_id").asString(), f.get("restaurante").asString(), f.get("clientes").asLong(), motivo);
    }
}
