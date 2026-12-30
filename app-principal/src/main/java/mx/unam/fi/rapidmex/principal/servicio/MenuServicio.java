package mx.unam.fi.rapidmex.principal.servicio;

import com.fasterxml.jackson.databind.ObjectMapper;
import mx.unam.fi.rapidmex.principal.modelo.Restaurante;
import mx.unam.fi.rapidmex.principal.repositorio.RestauranteRepositorio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

import static org.springframework.data.mongodb.core.query.Criteria.where;

/**
 * Restaurantes y menús. El menú se busca primero en Redis (menu:{restaurante_id}, 10 minutos)
 * y, si no está, en MongoDB. Si Redis no responde, se lee directo de MongoDB.
 */
@Service
public class MenuServicio {

    private static final Logger log = LoggerFactory.getLogger(MenuServicio.class);
    static final Duration TTL_MENU = Duration.ofMinutes(10);

    private final MongoTemplate mongo;
    private final RestauranteRepositorio restaurantes;
    private final StringRedisTemplate redis;
    private final ObjectMapper json = new ObjectMapper();

    public MenuServicio(MongoTemplate mongo, RestauranteRepositorio restaurantes, StringRedisTemplate redis) {
        this.mongo = mongo;
        this.restaurantes = restaurantes;
        this.redis = redis;
    }

    public static String llaveMenu(String restauranteId) {
        return "menu:" + restauranteId;
    }

    /** Restaurantes activos, sin el menú; usa el índice { activo: 1, categoria.clave: 1 }. */
    public List<Restaurante> buscar(String categoria, String texto) {
        Criteria c = where("activo").is(true);
        if (categoria != null && !categoria.isBlank()) {
            c = c.and("categoria.clave").is(categoria);
        }
        if (texto != null && !texto.isBlank()) {
            c = c.and("nombre").regex(Pattern.quote(texto.trim()), "i");
        }
        Query q = new Query(c).with(Sort.by("nombre"));
        q.fields().exclude("menu");
        return mongo.find(q, Restaurante.class);
    }

    public List<Restaurante.Categoria> categorias() {
        return buscar(null, null).stream().map(Restaurante::categoria).filter(Objects::nonNull).distinct()
                .sorted(Comparator.comparing(Restaurante.Categoria::nombre)).toList();
    }

    /** Restaurante activo con su menú, desde la caché si está. */
    public Optional<Restaurante> restaurante(String id) {
        String llave = llaveMenu(id);
        try {
            String guardado = redis.opsForValue().get(llave);
            if (guardado != null) {
                log.info("Menú {} leído de Redis", id);
                return Optional.of(json.readValue(guardado, Restaurante.class));
            }
        } catch (Exception e) {
            log.warn("Caché de menús no disponible ({}); se lee de MongoDB", e.getMessage());
        }
        Optional<Restaurante> r = restaurantes.findById(id).filter(Restaurante::activo);
        log.info("Menú {} leído de MongoDB", id);
        r.ifPresent(x -> {
            try {
                redis.opsForValue().set(llave, json.writeValueAsString(x), TTL_MENU);
            } catch (Exception e) {
                log.warn("No se pudo guardar el menú {} en Redis: {}", id, e.getMessage());
            }
        });
        return r;
    }

    /** Lectura directa de MongoDB: al confirmar un pedido se usan los precios vigentes, no la copia en caché. */
    public Optional<Restaurante> restauranteActual(String id) {
        return restaurantes.findById(id).filter(Restaurante::activo);
    }
}
