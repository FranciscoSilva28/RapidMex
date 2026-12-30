package mx.unam.fi.rapidmex.principal.servicio;

import com.mongodb.client.result.UpdateResult;
import mx.unam.fi.rapidmex.eventos.Eventos;
import mx.unam.fi.rapidmex.principal.modelo.Cliente;
import mx.unam.fi.rapidmex.principal.modelo.Direccion;
import mx.unam.fi.rapidmex.principal.modelo.Estados;
import mx.unam.fi.rapidmex.principal.modelo.Pedido;
import mx.unam.fi.rapidmex.principal.modelo.Repartidor;
import mx.unam.fi.rapidmex.principal.modelo.Restaurante;
import mx.unam.fi.rapidmex.principal.repositorio.ClienteRepositorio;
import mx.unam.fi.rapidmex.principal.repositorio.PedidoRepositorio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.Year;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

/**
 * Crea y cobra pedidos.
 * El cobro guarda pago, nuevo estado, repartidor y evento en una sola actualización del pedido
 * (atómica en MongoDB) con el filtro estado: creado, así que un pedido nunca se cobra dos veces.
 * Si la aplicación se detiene entre la creación y el cobro, el pedido queda en "creado" y
 * reintentarCobros lo cobra después.
 */
@Service
public class PedidoServicio {

    private static final Logger log = LoggerFactory.getLogger(PedidoServicio.class);
    static final ZoneId ZONA = ZoneId.of("America/Mexico_City");
    static final Duration ESPERA_REINTENTO = Duration.ofMinutes(2);

    private final MongoTemplate mongo;
    private final PedidoRepositorio pedidos;
    private final ClienteRepositorio clientes;
    private final CarritoServicio carritos;
    private final MenuServicio menus;
    private final Identificadores ids;
    private final PagoSimulado pagos;
    private final PublicadorEventos publicador;
    private final int costoEnvio;

    public PedidoServicio(MongoTemplate mongo, PedidoRepositorio pedidos, ClienteRepositorio clientes,
                          CarritoServicio carritos, MenuServicio menus, Identificadores ids, PagoSimulado pagos,
                          PublicadorEventos publicador, @Value("${rapidmex.costo-envio}") int costoEnvio) {
        this.mongo = mongo;
        this.pedidos = pedidos;
        this.clientes = clientes;
        this.carritos = carritos;
        this.menus = menus;
        this.ids = ids;
        this.pagos = pagos;
        this.publicador = publicador;
        this.costoEnvio = costoEnvio;
    }

    /** Convierte el carrito en un pedido (estado creado), vacía el carrito y lo cobra. */
    public Pedido confirmar(String clienteId, String etiquetaDireccion, String tarjeta) {
        Carrito carrito = carritos.ver(clienteId);
        if (carrito.estaVacio()) {
            throw new ErrorNegocio("Tu carrito está vacío");
        }
        Cliente cliente = clientes.findById(clienteId).orElseThrow(() -> new ErrorNegocio("Cliente no encontrado"));
        Direccion destino = cliente.direccion(etiquetaDireccion)
                .orElseThrow(() -> new ErrorNegocio("Elige una dirección de entrega"));
        Restaurante r = menus.restauranteActual(carrito.restaurante().id())
                .orElseThrow(() -> new ErrorNegocio("El restaurante ya no está disponible"));

        List<Pedido.Producto> productos = new ArrayList<>();
        for (Carrito.Linea linea : carrito.lineas()) {
            Restaurante.Platillo p = r.platillo(linea.platillo().platilloId()).filter(Restaurante.Platillo::disponible)
                    .orElseThrow(() -> new ErrorNegocio(linea.platillo().nombre() + " ya no está disponible"));
            productos.add(new Pedido.Producto(p.platilloId(), p.nombre(), linea.cantidad(), p.precio()));
        }
        int subtotal = productos.stream().mapToInt(Pedido.Producto::importe).sum();
        var totales = new Pedido.Totales(subtotal, costoEnvio, 0, subtotal + costoEnvio);
        String prefijo = "PED-" + Year.now(ZONA) + "-";

        Pedido pedido = ids.conReintento(() -> pedidos.insert(new Pedido(ids.siguiente("pedidos", prefijo, 5),
                Estados.CREADO, Instant.now(), new Pedido.ClienteRef(cliente.id(), cliente.nombre()),
                new Pedido.RestauranteRef(r.id(), r.nombre()), null, productos, totales, destino,
                null, null, null)));
        log.info("Pedido {} creado: {} productos, total ${}", pedido.id(), productos.size(), totales.total());
        carritos.vaciar(clienteId);
        return cobrar(pedido.id(), tarjeta);
    }

    /** Cobra un pedido que sigue en "creado"; si ya no lo está, no hace nada. */
    public Pedido cobrar(String pedidoId, String tarjeta) {
        Pedido p = pedidos.findById(pedidoId).orElseThrow(() -> new ErrorNegocio("Pedido no encontrado"));
        if (!Estados.CREADO.equals(p.estado())) {
            return p;
        }
        int monto = p.totales().total();
        Instant ahora = Instant.now();
        Query sigueCreado = query(where("_id").is(pedidoId).and("estado").is(Estados.CREADO));

        if (!pagos.cobrar(pedidoId, monto, tarjeta)) {
            mongo.updateFirst(sigueCreado, new Update().set("estado", Estados.CANCELADO)
                    .set("pago", new Pedido.Pago(monto, Pedido.Pago.RECHAZADO, ahora)), Pedido.class);
            log.info("Pedido {} cancelado: pago rechazado", pedidoId);
            return pedidos.findById(pedidoId).orElseThrow();
        }

        Repartidor repartidor = tomarRepartidor();
        var evento = new Pedido.EventoPedido("EVT-" + UUID.randomUUID(), Eventos.PEDIDO_ACEPTADO, ahora, false);
        UpdateResult r = mongo.updateFirst(sigueCreado, new Update()
                .set("estado", Estados.ACEPTADO)
                .set("pago", new Pedido.Pago(monto, Pedido.Pago.APROBADO, ahora))
                .set("repartidor_id", repartidor == null ? null : repartidor.id())
                .set("evento", evento), Pedido.class);

        if (r.getModifiedCount() == 0) {
            // Otro proceso lo cobró primero: se devuelve el repartidor que se había apartado
            liberarRepartidor(repartidor == null ? null : repartidor.id());
            log.info("Pedido {} ya había sido cobrado; no se cobra de nuevo", pedidoId);
        } else {
            log.info("Pedido {} aceptado: pago aprobado, repartidor {}", pedidoId,
                    repartidor == null ? "pendiente" : repartidor.id());
            publicador.publicar(pedidoId);
        }
        return pedidos.findById(pedidoId).orElseThrow();
    }

    /** Aparta un repartidor disponible (findAndModify atómico); null si no hay ninguno. */
    private Repartidor tomarRepartidor() {
        return mongo.findAndModify(query(where("disponible").is(true)).with(Sort.by("_id")),
                new Update().set("disponible", false), FindAndModifyOptions.options().returnNew(true), Repartidor.class);
    }

    void liberarRepartidor(String repartidorId) {
        if (repartidorId != null) {
            mongo.updateFirst(query(where("_id").is(repartidorId)), new Update().set("disponible", true), Repartidor.class);
        }
    }

    /** Cobra los pedidos que quedaron en "creado" (la aplicación se detuvo antes del cobro). */
    @Scheduled(fixedDelayString = "${rapidmex.reintentos.cobros-ms}", initialDelay = 30_000)
    public void reintentarCobros() {
        Query q = query(where("estado").is(Estados.CREADO).and("fecha_creacion").lt(Instant.now().minus(ESPERA_REINTENTO)))
                .with(Sort.by("fecha_creacion")).limit(20);
        for (Pedido p : mongo.find(q, Pedido.class)) {
            try {
                log.info("Reintentando el cobro del pedido {}", p.id());
                cobrar(p.id(), null);
            } catch (RuntimeException e) {
                log.warn("No se pudo cobrar el pedido {}: {}", p.id(), e.getMessage());
            }
        }
    }
}
