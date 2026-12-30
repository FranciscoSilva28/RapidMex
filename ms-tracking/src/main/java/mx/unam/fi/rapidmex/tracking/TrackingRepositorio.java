package mx.unam.fi.rapidmex.tracking;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.PreparedStatement;
import com.datastax.oss.driver.api.core.cql.Row;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Acceso a Cassandra (keyspace tracking). Cada consulta lee una sola partición (pedido_id).
 */
@Repository
public class TrackingRepositorio {

    public record Posicion(String pedidoId, String repartidorId, double latitud, double longitud, Instant instante) {
    }

    public record Estado(String estado, Instant instante, String repartidorId) {
    }

    private final CqlSession cql;
    private final PreparedStatement insertaPosicion;
    private final PreparedStatement insertaEstado;
    private final PreparedStatement ultimaPosicion;
    private final PreparedStatement posiciones;
    private final PreparedStatement estados;

    public TrackingRepositorio(CqlSession cql) {
        this.cql = cql;
        insertaPosicion = cql.prepare("INSERT INTO tracking.posiciones_por_pedido "
                + "(pedido_id, instante, repartidor_id, latitud, longitud) VALUES (?, ?, ?, ?, ?)");
        insertaEstado = cql.prepare("INSERT INTO tracking.estados_por_pedido "
                + "(pedido_id, instante, estado, repartidor_id) VALUES (?, ?, ?, ?)");
        ultimaPosicion = cql.prepare("SELECT pedido_id, instante, repartidor_id, latitud, longitud "
                + "FROM tracking.posiciones_por_pedido WHERE pedido_id = ? LIMIT 1");
        posiciones = cql.prepare("SELECT pedido_id, instante, repartidor_id, latitud, longitud "
                + "FROM tracking.posiciones_por_pedido WHERE pedido_id = ? LIMIT ?");
        estados = cql.prepare("SELECT estado, instante, repartidor_id FROM tracking.estados_por_pedido WHERE pedido_id = ?");
    }

    public void guardarPosicion(Posicion p) {
        cql.execute(insertaPosicion.bind(p.pedidoId(), p.instante(), p.repartidorId(), p.latitud(), p.longitud()));
    }

    public void guardarEstado(String pedidoId, String estado, String repartidorId, Instant instante) {
        cql.execute(insertaEstado.bind(pedidoId, instante, estado, repartidorId));
    }

    public Optional<Posicion> ultimaPosicion(String pedidoId) {
        return Optional.ofNullable(cql.execute(ultimaPosicion.bind(pedidoId)).one()).map(TrackingRepositorio::posicion);
    }

    /** Recorrido en orden cronológico (la tabla lo guarda del más reciente al más antiguo). */
    public List<Posicion> recorrido(String pedidoId, int limite) {
        List<Posicion> r = new ArrayList<>();
        cql.execute(posiciones.bind(pedidoId, limite)).forEach(f -> r.add(posicion(f)));
        Collections.reverse(r);
        return r;
    }

    /** Estados en orden cronológico. */
    public List<Estado> estados(String pedidoId) {
        List<Estado> r = new ArrayList<>();
        cql.execute(estados.bind(pedidoId)).forEach(f ->
                r.add(new Estado(f.getString("estado"), f.getInstant("instante"), f.getString("repartidor_id"))));
        Collections.reverse(r);
        return r;
    }

    private static Posicion posicion(Row f) {
        return new Posicion(f.getString("pedido_id"), f.getString("repartidor_id"), f.getDouble("latitud"),
                f.getDouble("longitud"), f.getInstant("instante"));
    }
}
