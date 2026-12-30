package mx.unam.fi.rapidmex.eventos;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lee el stream con un grupo de consumidores (XREADGROUP) y confirma cada evento con XACK
 * solo después de procesarlo. Si el manejador falla, el evento queda pendiente y se vuelve a
 * intentar: al arrancar y cada 30 segundos se leen los pendientes de este consumidor (id 0).
 * El nombre del consumidor es fijo para que, al reiniciar, la aplicación recupere sus pendientes.
 * Con un ManejadorAsincrono el XACK se hace cuando termina la tarea (por ejemplo, un recorrido
 * simulado); mientras tanto el evento sigue pendiente y no se entrega dos veces a la vez.
 */
public class ConsumidorEventos implements SmartLifecycle {

    /** Procesa un evento; si lanza una excepción, el evento no se confirma. */
    @FunctionalInterface
    public interface Manejador {
        void manejar(Evento evento) throws Exception;
    }

    /** Procesa un evento en segundo plano; el evento se confirma cuando la tarea termina sin error. */
    @FunctionalInterface
    public interface ManejadorAsincrono {
        CompletionStage<?> manejar(Evento evento) throws Exception;
    }

    private static final Logger log = LoggerFactory.getLogger(ConsumidorEventos.class);
    private static final Duration ESPERA_LECTURA = Duration.ofSeconds(2);
    private static final Duration REVISION_PENDIENTES = Duration.ofSeconds(30);

    private final StringRedisTemplate redis;
    private final BusEventos bus;
    private final String grupo;
    private final String consumidor;
    private final ManejadorAsincrono manejador;
    private final Set<RecordId> enCurso = ConcurrentHashMap.newKeySet();

    private volatile boolean activo;
    private Thread hilo;

    public ConsumidorEventos(StringRedisTemplate redis, BusEventos bus, String grupo, String consumidor,
                             Manejador manejador) {
        this(redis, bus, grupo, consumidor, (ManejadorAsincrono) evento -> {
            manejador.manejar(evento);
            return CompletableFuture.completedFuture(null);
        });
    }

    public ConsumidorEventos(StringRedisTemplate redis, BusEventos bus, String grupo, String consumidor,
                             ManejadorAsincrono manejador) {
        this.redis = redis;
        this.bus = bus;
        this.grupo = grupo;
        this.consumidor = consumidor;
        this.manejador = manejador;
    }

    /** Eventos recibidos cuyo procesamiento aún no termina. */
    public int enCurso() {
        return enCurso.size();
    }

    @Override
    public void start() {
        activo = true;
        hilo = new Thread(this::ciclo, "eventos-" + grupo);
        hilo.setDaemon(true);
        hilo.start();
    }

    @Override
    public void stop() {
        activo = false;
        if (hilo != null) {
            try {
                hilo.join(ESPERA_LECTURA.toMillis() + 1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public boolean isRunning() {
        return activo;
    }

    private void ciclo() {
        boolean grupoListo = false;
        Instant siguienteRevision = Instant.EPOCH;
        while (activo) {
            try {
                if (!grupoListo) {
                    bus.crearGrupo(grupo);
                    grupoListo = true;
                    log.info("Consumidor '{}' del grupo '{}' escuchando {}", consumidor, grupo, bus.stream());
                }
                if (Instant.now().isAfter(siguienteRevision)) {
                    procesar(leer(ReadOffset.from("0"), false));
                    siguienteRevision = Instant.now().plus(REVISION_PENDIENTES);
                }
                procesar(leer(ReadOffset.lastConsumed(), true));
            } catch (RuntimeException e) {
                if (!activo) {
                    break;
                }
                log.warn("Consumidor '{}': {}. Se reintenta en 5 s", grupo, e.getMessage());
                grupoListo = false;
                siguienteRevision = Instant.EPOCH;
                dormir(5000);
            }
        }
    }

    private List<MapRecord<String, Object, Object>> leer(ReadOffset desde, boolean bloquear) {
        StreamReadOptions opciones = StreamReadOptions.empty().count(20);
        if (bloquear) {
            opciones = opciones.block(ESPERA_LECTURA);
        }
        List<MapRecord<String, Object, Object>> registros = redis.opsForStream()
                .read(Consumer.from(grupo, consumidor), opciones, StreamOffset.create(bus.stream(), desde));
        return registros == null ? List.of() : registros;
    }

    private void procesar(List<MapRecord<String, Object, Object>> registros) {
        for (MapRecord<String, Object, Object> registro : registros) {
            RecordId id = registro.getId();
            if (!enCurso.add(id)) {
                continue;   // ya se está procesando (llegó otra vez en la revisión de pendientes)
            }
            Map<String, String> campos = new HashMap<>();
            registro.getValue().forEach((k, v) -> campos.put(String.valueOf(k), String.valueOf(v)));
            CompletionStage<?> tarea;
            Evento evento = null;
            try {
                if (campos.isEmpty()) {
                    tarea = CompletableFuture.completedFuture(null);   // entrada borrada del stream
                } else {
                    evento = Evento.deCampos(campos);
                    tarea = manejador.manejar(evento);
                }
            } catch (Exception e) {
                tarea = CompletableFuture.failedFuture(e);
            }
            Evento ev = evento;
            tarea.whenComplete((r, error) -> {
                try {
                    if (error == null) {
                        redis.opsForStream().acknowledge(bus.stream(), grupo, id);
                        if (ev != null) {
                            log.info("Evento {} ({}, {}) procesado por '{}'", id, ev.tipo(), ev.pedidoId(), grupo);
                        }
                    } else {
                        log.warn("Evento {} no procesado por '{}' ({}); queda pendiente", id, grupo, error.toString());
                    }
                } catch (RuntimeException e) {
                    log.warn("No se pudo confirmar el evento {}: {}", id, e.getMessage());
                } finally {
                    enCurso.remove(id);
                }
            });
        }
    }

    private static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
