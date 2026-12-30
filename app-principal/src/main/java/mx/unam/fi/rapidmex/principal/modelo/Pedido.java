package mx.unam.fi.rapidmex.principal.modelo;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;
import java.util.List;

/**
 * Pedido con su pago y su evento (outbox) embebidos. Copia nombres y precios del momento de la compra.
 * direccion_entrega y fecha_entrega no están en el validador; este no prohíbe campos adicionales.
 */
@Document("pedidos")
public record Pedido(@Id String id,
                     String estado,
                     @Field("fecha_creacion") Instant fechaCreacion,
                     ClienteRef cliente,
                     RestauranteRef restaurante,
                     @Field("repartidor_id") String repartidorId,
                     List<Producto> productos,
                     Totales totales,
                     @Field("direccion_entrega") Direccion direccionEntrega,
                     Pago pago,
                     EventoPedido evento,
                     @Field("fecha_entrega") Instant fechaEntrega) {

    public record ClienteRef(@Field("cliente_id") String clienteId, String nombre) {
    }

    public record RestauranteRef(@Field("restaurante_id") String restauranteId, String nombre) {
    }

    public record Producto(@Field("platillo_id") String platilloId, String nombre, int cantidad,
                           @Field("precio_unitario") int precioUnitario) {
        public int importe() {
            return cantidad * precioUnitario;
        }
    }

    public record Totales(int subtotal, @Field("costo_envio") int costoEnvio, Integer descuento, int total) {
    }

    public record Pago(int monto, String estado, Instant fecha) {
        public static final String APROBADO = "aprobado";
        public static final String RECHAZADO = "rechazado";
    }

    /** Evento pendiente de publicar en Redis (patrón outbox). */
    public record EventoPedido(@Field("evento_id") String eventoId, String tipo, Instant fecha, boolean publicado) {
    }
}
