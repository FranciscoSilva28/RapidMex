package mx.unam.fi.rapidmex.principal.servicio;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Consultas REST a ms-tracking y ms-recomendaciones. Tienen tiempos de espera cortos y, si el
 * servicio no responde, devuelven "no disponible": la venta no depende de ellos.
 */
@Component
public class ServiciosExternos {

    private static final Logger log = LoggerFactory.getLogger(ServiciosExternos.class);

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Posicion(String repartidorId, double latitud, double longitud, Instant instante) {
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record EstadoTracking(String estado, Instant instante, String repartidorId) {
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Sugerencia(String platilloId, String platillo, String restauranteId, String restaurante,
                             long clientes, String motivo) {
        public boolean porSimilares() {
            return "similares".equals(motivo);
        }
    }

    public record Seguimiento(boolean disponible, Posicion posicion, List<EstadoTracking> estados,
                              List<Posicion> recorrido) {
        static Seguimiento noDisponible() {
            return new Seguimiento(false, null, List.of(), List.of());
        }
    }

    private final RestClient tracking;
    private final RestClient recomendaciones;

    public ServiciosExternos(RestClient.Builder builder,
                             @Value("${rapidmex.tracking.url}") String urlTracking,
                             @Value("${rapidmex.recomendaciones.url}") String urlRecomendaciones) {
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(1000);
        fabrica.setReadTimeout(2000);
        this.tracking = builder.clone().baseUrl(urlTracking).requestFactory(fabrica).build();
        this.recomendaciones = builder.clone().baseUrl(urlRecomendaciones).requestFactory(fabrica).build();
    }

    /** GET /api/pedidos/{id}/posicion (404 si aún no hay), /estados y /recorrido de ms-tracking. */
    public Seguimiento seguimiento(String pedidoId) {
        try {
            Posicion posicion = tracking.get().uri("/api/pedidos/{id}/posicion", pedidoId)
                    .exchange((req, res) -> res.getStatusCode().is2xxSuccessful() ? res.bodyTo(Posicion.class) : null);
            List<EstadoTracking> estados = tracking.get().uri("/api/pedidos/{id}/estados", pedidoId)
                    .retrieve().body(new ParameterizedTypeReference<List<EstadoTracking>>() { });
            List<Posicion> recorrido = tracking.get().uri("/api/pedidos/{id}/recorrido", pedidoId)
                    .retrieve().body(new ParameterizedTypeReference<List<Posicion>>() { });
            return new Seguimiento(true, posicion, estados == null ? List.of() : estados,
                    recorrido == null ? List.of() : recorrido);
        } catch (RestClientException e) {
            log.debug("ms-tracking no disponible: {}", e.getMessage());
            return Seguimiento.noDisponible();
        }
    }

    /** GET /api/clientes/{id}/sugerencias de ms-recomendaciones; vacío si no responde. */
    public Optional<List<Sugerencia>> sugerencias(String clienteId) {
        try {
            List<Sugerencia> s = recomendaciones.get().uri("/api/clientes/{id}/sugerencias", clienteId)
                    .retrieve().body(new ParameterizedTypeReference<List<Sugerencia>>() { });
            return Optional.of(s == null ? List.of() : s);
        } catch (RestClientException e) {
            log.debug("ms-recomendaciones no disponible: {}", e.getMessage());
            return Optional.empty();
        }
    }
}
