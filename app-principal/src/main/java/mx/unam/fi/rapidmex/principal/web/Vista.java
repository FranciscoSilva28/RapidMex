package mx.unam.fi.rapidmex.principal.web;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/** Ayudas para las plantillas: ${@vista.fecha(...)}, ${@vista.estado(...)}. */
@Component("vista")
public class Vista {

    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.of("America/Mexico_City"));

    private static final Map<String, String> ESTADOS = Map.of(
            "creado", "Creado", "aceptado", "Aceptado", "en_preparacion", "En preparación",
            "en_camino", "En camino", "entregado", "Entregado", "cancelado", "Cancelado", "fallido", "Fallido");

    public String fecha(Instant instante) {
        return instante == null ? "" : FORMATO.format(instante);
    }

    public String estado(String estado) {
        return ESTADOS.getOrDefault(estado, estado);
    }
}
