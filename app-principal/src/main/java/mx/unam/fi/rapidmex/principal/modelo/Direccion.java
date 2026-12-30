package mx.unam.fi.rapidmex.principal.modelo;

/** Dirección de un cliente (embebida en clientes y copiada en el pedido como dirección de entrega). */
public record Direccion(String etiqueta, String direccion, double latitud, double longitud) {
}
