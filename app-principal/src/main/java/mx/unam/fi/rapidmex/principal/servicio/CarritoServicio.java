package mx.unam.fi.rapidmex.principal.servicio;

import mx.unam.fi.rapidmex.principal.modelo.Restaurante;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Carrito en Redis: Hash carrito:{cliente_id} con platillo_id → cantidad; vence a las 24 horas.
 * Un carrito solo tiene platillos de un restaurante, que se obtiene del propio platillo_id
 * (PLA-0001-03 pertenece a REST-0001).
 */
@Service
public class CarritoServicio {

    static final Duration TTL_CARRITO = Duration.ofHours(24);
    static final int MAX_CANTIDAD = 50;

    private final StringRedisTemplate redis;
    private final MenuServicio menus;
    private final int costoEnvio;

    public CarritoServicio(StringRedisTemplate redis, MenuServicio menus,
                           @Value("${rapidmex.costo-envio}") int costoEnvio) {
        this.redis = redis;
        this.menus = menus;
        this.costoEnvio = costoEnvio;
    }

    public static String llave(String clienteId) {
        return "carrito:" + clienteId;
    }

    public static String restauranteDe(String platilloId) {
        String[] partes = platilloId == null ? new String[0] : platilloId.split("-");
        if (partes.length != 3 || !partes[0].equals("PLA")) {
            throw new ErrorNegocio("Platillo inválido: " + platilloId);
        }
        return "REST-" + partes[1];
    }

    private HashOperations<String, String, String> hash() {
        return redis.opsForHash();
    }

    /**
     * Suma la cantidad al platillo. Si el carrito tenía platillos de otro restaurante, lo vacía antes;
     * en ese caso devuelve true.
     */
    public boolean agregar(String clienteId, String platilloId, int cantidad) {
        validarCantidad(cantidad);
        Restaurante r = menus.restaurante(restauranteDe(platilloId))
                .orElseThrow(() -> new ErrorNegocio("El restaurante no está disponible"));
        r.platillo(platilloId).filter(Restaurante.Platillo::disponible)
                .orElseThrow(() -> new ErrorNegocio("El platillo no está disponible"));
        String llave = llave(clienteId);
        boolean otroRestaurante = hash().keys(llave).stream().anyMatch(k -> !restauranteDe(k).equals(r.id()));
        if (otroRestaurante) {
            redis.delete(llave);
        }
        long nueva = hash().increment(llave, platilloId, cantidad);
        if (nueva > MAX_CANTIDAD) {
            hash().put(llave, platilloId, String.valueOf(MAX_CANTIDAD));
        }
        redis.expire(llave, TTL_CARRITO);
        return otroRestaurante;
    }

    public void cambiar(String clienteId, String platilloId, int cantidad) {
        String llave = llave(clienteId);
        if (cantidad <= 0) {
            hash().delete(llave, platilloId);
            return;
        }
        validarCantidad(cantidad);
        if (hash().hasKey(llave, platilloId)) {
            hash().put(llave, platilloId, String.valueOf(cantidad));
            redis.expire(llave, TTL_CARRITO);
        }
    }

    public void quitar(String clienteId, String platilloId) {
        hash().delete(llave(clienteId), platilloId);
    }

    public void vaciar(String clienteId) {
        redis.delete(llave(clienteId));
    }

    /** Número de artículos (para el menú superior). */
    public int articulos(String clienteId) {
        return hash().values(llave(clienteId)).stream().mapToInt(Integer::parseInt).sum();
    }

    public Carrito ver(String clienteId) {
        Map<String, String> guardado = new TreeMap<>(hash().entries(llave(clienteId)));
        if (guardado.isEmpty()) {
            return Carrito.vacio();
        }
        String restauranteId = restauranteDe(guardado.keySet().iterator().next());
        Restaurante r = menus.restaurante(restauranteId).orElse(null);
        if (r == null) {
            vaciar(clienteId);
            return Carrito.vacio();
        }
        List<Carrito.Linea> lineas = new ArrayList<>();
        guardado.forEach((platilloId, cantidad) -> r.platillo(platilloId)
                .ifPresentOrElse(p -> lineas.add(new Carrito.Linea(p, Integer.parseInt(cantidad))),
                        () -> quitar(clienteId, platilloId)));
        if (lineas.isEmpty()) {
            return Carrito.vacio();
        }
        int subtotal = lineas.stream().mapToInt(Carrito.Linea::importe).sum();
        return new Carrito(r, lineas, subtotal, costoEnvio, subtotal + costoEnvio);
    }

    private static void validarCantidad(int cantidad) {
        if (cantidad < 1 || cantidad > MAX_CANTIDAD) {
            throw new ErrorNegocio("La cantidad debe estar entre 1 y " + MAX_CANTIDAD);
        }
    }
}
