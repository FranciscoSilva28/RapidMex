package mx.unam.fi.rapidmex.eventos;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.nio.charset.StandardCharsets;

/**
 * Publica eventos en el stream y crea los grupos de consumidores.
 * El nombre del stream es eventos:pedidos; las pruebas de integración usan otro para no mezclar
 * sus eventos con los que leen las aplicaciones en ejecución.
 */
public class BusEventos {

    private static final Logger log = LoggerFactory.getLogger(BusEventos.class);

    private final StringRedisTemplate redis;
    private final String stream;

    public BusEventos(StringRedisTemplate redis) {
        this(redis, Eventos.STREAM);
    }

    public BusEventos(StringRedisTemplate redis, String stream) {
        this.redis = redis;
        this.stream = stream;
    }

    public String stream() {
        return stream;
    }

    /** XADD <stream> * evento_id ... ; devuelve el id que asignó Redis. */
    public String publicar(Evento evento) {
        RecordId id = redis.opsForStream().add(StreamRecords.newRecord().in(stream).ofMap(evento.aCampos()));
        return id == null ? null : id.getValue();
    }

    /**
     * XGROUP CREATE <stream> grupo 0 MKSTREAM. Empieza en 0 para que un grupo nuevo también reciba
     * los eventos anteriores; si el grupo ya existe (BUSYGROUP) no hace nada.
     */
    public void crearGrupo(String grupo) {
        try {
            redis.execute((RedisCallback<String>) (RedisConnection c) -> c.streamCommands().xGroupCreate(
                    stream.getBytes(StandardCharsets.UTF_8), grupo, ReadOffset.from("0"), true));
            log.info("Grupo de consumidores '{}' creado en {}", grupo, stream);
        } catch (RuntimeException e) {
            if (!mencionaBusyGroup(e)) {
                throw e;
            }
            log.debug("El grupo '{}' ya existía", grupo);
        }
    }

    private static boolean mencionaBusyGroup(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t.getMessage() != null && t.getMessage().contains("BUSYGROUP")) {
                return true;
            }
        }
        return false;
    }
}
