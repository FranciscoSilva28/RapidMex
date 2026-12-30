package mx.unam.fi.rapidmex.eventos;

import java.time.Instant;

/**
 * Datos del evento pedido.entregado (lo publica ms-tracking; lo consume app-principal).
 */
public record DatosPedidoEntregado(String repartidorId, Instant fechaEntrega) {
}
