package mx.unam.fi.rapidmex.tracking;

import jakarta.annotation.PreDestroy;
import mx.unam.fi.rapidmex.eventos.BusEventos;
import mx.unam.fi.rapidmex.eventos.DatosPedidoAceptado;
import mx.unam.fi.rapidmex.eventos.DatosPedidoEntregado;
import mx.unam.fi.rapidmex.eventos.Evento;
import mx.unam.fi.rapidmex.eventos.Eventos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Simula a los repartidores. Por cada pedido.aceptado: aceptado → en_preparacion → en_camino →
 * posiciones GPS → entregado, y publica pedido.entregado. El evento de entrada se confirma (XACK)
 * cuando termina el recorrido; si la aplicación se detiene a la mitad, al volver lo recibe de nuevo
 * como pendiente y continúa: los estados que ya están en Cassandra no se repiten y, si ya estaba
 * entregado, solo vuelve a publicar pedido.entregado (app-principal lo ignora si ya lo procesó).
 */
@Service
public class Simulador {

    private static final Logger log = LoggerFactory.getLogger(Simulador.class);
    static final int MAX_REINTENTOS = 5;

    private final TrackingRepositorio repo;
    private final BusEventos bus;
    private final ScheduledExecutorService reloj = Executors.newScheduledThreadPool(4);
    private final Duration preparacion;
    private final Duration salida;
    private final Duration intervalo;
    private final int puntos;

    public Simulador(TrackingRepositorio repo, BusEventos bus,
                     @Value("${rapidmex.simulacion.preparacion}") Duration preparacion,
                     @Value("${rapidmex.simulacion.salida}") Duration salida,
                     @Value("${rapidmex.simulacion.intervalo}") Duration intervalo,
                     @Value("${rapidmex.simulacion.puntos}") int puntos) {
        this.repo = repo;
        this.bus = bus;
        this.preparacion = preparacion;
        this.salida = salida;
        this.intervalo = intervalo;
        this.puntos = puntos;
    }

    /** Un paso del recorrido y la espera antes de ejecutarlo. */
    private record Paso(Duration espera, String descripcion, Runnable accion) {
    }

    public CompletableFuture<Void> manejar(Evento evento) {
        if (!Eventos.PEDIDO_ACEPTADO.equals(evento.tipo())) {
            return CompletableFuture.completedFuture(null);
        }
        DatosPedidoAceptado d = evento.datosComo(DatosPedidoAceptado.class);
        String pedido = evento.pedidoId();
        String rep = d.repartidorId();
        Set<String> previos = repo.estados(pedido).stream().map(TrackingRepositorio.Estado::estado)
                .collect(Collectors.toSet());

        List<Paso> pasos = new ArrayList<>();
        if (previos.contains("entregado")) {
            log.info("Pedido {} ya estaba entregado en Cassandra; se vuelve a publicar pedido.entregado", pedido);
        } else {
            Ruta.Punto destino = d.destino() == null ? Ruta.CENTRO_CDMX
                    : new Ruta.Punto(d.destino().latitud(), d.destino().longitud());
            Ruta.Punto origen = Ruta.origen(d.restauranteId(), destino);
            if (previos.isEmpty()) {
                log.info("Pedido {}: inicia la simulación (repartidor {})", pedido, rep);
            } else {
                log.info("Pedido {}: se reanuda la simulación; estados previos {}", pedido, previos);
            }
            agregarEstado(pasos, previos, Duration.ZERO, pedido, "aceptado", rep);
            agregarEstado(pasos, previos, preparacion, pedido, "en_preparacion", rep);
            agregarEstado(pasos, previos, salida, pedido, "en_camino", rep);
            repo.guardarPosicion(new TrackingRepositorio.Posicion(pedido, rep, origen.latitud(), origen.longitud(), Instant.now()));
            for (Ruta.Punto p : Ruta.puntos(origen, destino, puntos)) {
                pasos.add(new Paso(intervalo, "posición", () -> repo.guardarPosicion(
                        new TrackingRepositorio.Posicion(pedido, rep, p.latitud(), p.longitud(), Instant.now()))));
            }
            pasos.add(new Paso(Duration.ZERO, "entregado", () -> repo.guardarEstado(pedido, "entregado", rep, Instant.now())));
        }
        pasos.add(new Paso(Duration.ZERO, "pedido.entregado", () -> {
            Instant ahora = Instant.now();
            bus.publicar(Evento.nuevo("EVT-" + pedido + "-entregado", Eventos.PEDIDO_ENTREGADO, pedido, ahora,
                    new DatosPedidoEntregado(rep, ahora)));
            log.info("Pedido {} entregado; publicado pedido.entregado", pedido);
        }));

        CompletableFuture<Void> fin = new CompletableFuture<>();
        programar(pasos, 0, 0, fin, pedido);
        return fin;
    }

    private void agregarEstado(List<Paso> pasos, Set<String> previos, Duration espera, String pedido, String estado,
                               String rep) {
        if (!previos.contains(estado)) {
            pasos.add(new Paso(espera, estado, () -> repo.guardarEstado(pedido, estado, rep, Instant.now())));
        }
    }

    private void programar(List<Paso> pasos, int i, int intento, CompletableFuture<Void> fin, String pedido) {
        if (i == pasos.size()) {
            fin.complete(null);
            return;
        }
        Paso paso = pasos.get(i);
        long espera = intento == 0 ? paso.espera().toMillis() : 2000L * intento;
        reloj.schedule(() -> {
            try {
                paso.accion().run();
                programar(pasos, i + 1, 0, fin, pedido);
            } catch (RuntimeException e) {
                if (intento + 1 >= MAX_REINTENTOS) {
                    log.warn("Pedido {}: falló '{}' {} veces ({}); el evento queda pendiente", pedido,
                            paso.descripcion(), MAX_REINTENTOS, e.getMessage());
                    fin.completeExceptionally(e);
                } else {
                    log.warn("Pedido {}: falló '{}' ({}); se reintenta", pedido, paso.descripcion(), e.getMessage());
                    programar(pasos, i, intento + 1, fin, pedido);
                }
            }
        }, espera, TimeUnit.MILLISECONDS);
    }

    @PreDestroy
    void detener() {
        reloj.shutdownNow();
    }
}
