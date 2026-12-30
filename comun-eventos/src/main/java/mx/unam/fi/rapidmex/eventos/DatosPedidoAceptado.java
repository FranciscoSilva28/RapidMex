package mx.unam.fi.rapidmex.eventos;

import java.util.List;

/**
 * Datos del evento pedido.aceptado (lo publica app-principal; lo consumen ms-tracking y ms-recomendaciones).
 */
public record DatosPedidoAceptado(String clienteId, String clienteNombre,
                                  String restauranteId, String restauranteNombre,
                                  String repartidorId, Destino destino,
                                  List<Producto> productos, int total) {

    public record Destino(String direccion, double latitud, double longitud) {
    }

    public record Producto(String platilloId, String nombre, int cantidad) {
    }
}
