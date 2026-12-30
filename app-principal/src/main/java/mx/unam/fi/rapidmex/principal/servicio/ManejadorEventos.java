package mx.unam.fi.rapidmex.principal.servicio;

import mx.unam.fi.rapidmex.eventos.ConsumidorEventos;
import mx.unam.fi.rapidmex.eventos.DatosPedidoEntregado;
import mx.unam.fi.rapidmex.eventos.Evento;
import mx.unam.fi.rapidmex.eventos.Eventos;
import mx.unam.fi.rapidmex.principal.modelo.Estados;
import mx.unam.fi.rapidmex.principal.modelo.Pedido;
import mx.unam.fi.rapidmex.principal.modelo.Repartidor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import java.time.Instant;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

/**
 * Eventos que le interesan a app-principal: pedido.entregado (de ms-tracking).
 * Marca el pedido como entregado y libera al repartidor. Es idempotente: el filtro por estado
 * hace que un evento repetido no cambie nada. Los demás tipos se confirman sin hacer nada.
 */
@Component
public class ManejadorEventos implements ConsumidorEventos.Manejador {

    private static final Logger log = LoggerFactory.getLogger(ManejadorEventos.class);

    private final MongoTemplate mongo;

    public ManejadorEventos(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public void manejar(Evento evento) {
        if (!Eventos.PEDIDO_ENTREGADO.equals(evento.tipo())) {
            return;
        }
        DatosPedidoEntregado datos = evento.datosComo(DatosPedidoEntregado.class);
        Instant fecha = datos.fechaEntrega() != null ? datos.fechaEntrega() : evento.fecha();
        Pedido antes = mongo.findAndModify(
                query(where("_id").is(evento.pedidoId())
                        .and("estado").in(Estados.ACEPTADO, Estados.EN_PREPARACION, Estados.EN_CAMINO)),
                new Update().set("estado", Estados.ENTREGADO).set("fecha_entrega", fecha),
                FindAndModifyOptions.options().returnNew(false), Pedido.class);
        if (antes == null) {
            log.info("Pedido {}: ya estaba entregado o no existe; evento ignorado", evento.pedidoId());
            return;
        }
        if (antes.repartidorId() != null) {
            mongo.updateFirst(query(where("_id").is(antes.repartidorId())), new Update().set("disponible", true),
                    Repartidor.class);
        }
        log.info("Pedido {} entregado; repartidor {} disponible de nuevo", evento.pedidoId(), antes.repartidorId());
    }
}
