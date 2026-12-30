package mx.unam.fi.rapidmex.principal.servicio;

import mx.unam.fi.rapidmex.eventos.BusEventos;
import mx.unam.fi.rapidmex.eventos.DatosPedidoAceptado;
import mx.unam.fi.rapidmex.eventos.Evento;
import mx.unam.fi.rapidmex.eventos.Eventos;
import mx.unam.fi.rapidmex.principal.modelo.Pedido;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

/**
 * Outbox: el evento ya está guardado en el pedido (evento.publicado = false). Aquí se publica en el
 * stream y después se marca como publicado. Si Redis falla, la tarea periódica lo vuelve a intentar.
 * Si falla justo entre XADD y la marca, el evento se publica dos veces con el mismo evento_id; los
 * consumidores lo toleran porque sus operaciones son idempotentes (MERGE, filtros por estado).
 */
@Service
public class PublicadorEventos {

    private static final Logger log = LoggerFactory.getLogger(PublicadorEventos.class);

    private final MongoTemplate mongo;
    private final BusEventos bus;

    public PublicadorEventos(MongoTemplate mongo, BusEventos bus) {
        this.mongo = mongo;
        this.bus = bus;
    }

    public boolean publicar(String pedidoId) {
        Pedido p = mongo.findById(pedidoId, Pedido.class);
        return p != null && p.evento() != null && !p.evento().publicado() && publicar(p);
    }

    private boolean publicar(Pedido p) {
        var e = p.evento();
        try {
            var d = p.direccionEntrega();
            var datos = new DatosPedidoAceptado(p.cliente().clienteId(), p.cliente().nombre(),
                    p.restaurante().restauranteId(), p.restaurante().nombre(), p.repartidorId(),
                    d == null ? null : new DatosPedidoAceptado.Destino(d.direccion(), d.latitud(), d.longitud()),
                    p.productos().stream().map(x -> new DatosPedidoAceptado.Producto(x.platilloId(), x.nombre(), x.cantidad())).toList(),
                    p.totales().total());
            String id = bus.publicar(Evento.nuevo(e.eventoId(), e.tipo(), p.id(), e.fecha(), datos));
            mongo.updateFirst(query(where("_id").is(p.id()).and("evento.evento_id").is(e.eventoId())),
                    new Update().set("evento.publicado", true), Pedido.class);
            log.info("Evento {} ({}) del pedido {} publicado en {} con id {}", e.eventoId(), e.tipo(), p.id(),
                    bus.stream(), id);
            return true;
        } catch (RuntimeException ex) {
            log.warn("No se pudo publicar el evento del pedido {} ({}); se reintentará", p.id(), ex.getMessage());
            return false;
        }
    }

    /** Busca eventos sin publicar con el índice parcial { evento.fecha: 1 } (evento.publicado: false). */
    @Scheduled(fixedDelayString = "${rapidmex.reintentos.eventos-ms}", initialDelay = 5_000)
    public void publicarPendientes() {
        Query q = query(where("evento.publicado").is(false)).with(Sort.by("evento.fecha")).limit(50);
        try {
            mongo.find(q, Pedido.class).forEach(this::publicar);
        } catch (RuntimeException ex) {
            log.warn("No se pudieron revisar los eventos pendientes: {}", ex.getMessage());
        }
    }
}
