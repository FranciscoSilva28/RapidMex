package mx.unam.fi.rapidmex.eventos;

import com.fasterxml.jackson.core.JsonProcessingException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Un evento del stream eventos:pedidos. Campos: evento_id, tipo, pedido_id, fecha y datos (JSON).
 */
public record Evento(String eventoId, String tipo, String pedidoId, Instant fecha, String datos) {

    public static Evento nuevo(String eventoId, String tipo, String pedidoId, Instant fecha, Object datos) {
        try {
            return new Evento(eventoId, tipo, pedidoId, fecha, Eventos.JSON.writeValueAsString(datos));
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("No se pudieron convertir los datos del evento a JSON", e);
        }
    }

    /** Campos tal como se guardan en el stream. */
    public Map<String, String> aCampos() {
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put("evento_id", eventoId);
        campos.put("tipo", tipo);
        campos.put("pedido_id", pedidoId);
        campos.put("fecha", fecha.toString());
        campos.put("datos", datos == null ? "{}" : datos);
        return campos;
    }

    public static Evento deCampos(Map<String, String> campos) {
        String fecha = campos.get("fecha");
        return new Evento(campos.get("evento_id"), campos.get("tipo"), campos.get("pedido_id"),
                fecha == null ? null : Instant.parse(fecha), campos.getOrDefault("datos", "{}"));
    }

    public <T> T datosComo(Class<T> clase) {
        try {
            return Eventos.JSON.readValue(datos, clase);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Datos inválidos en el evento " + eventoId, e);
        }
    }
}
