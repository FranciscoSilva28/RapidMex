package mx.unam.fi.rapidmex.principal.modelo;

/** Estados de un pedido (los mismos que acepta el validador de la colección pedidos). */
public final class Estados {
    public static final String CREADO = "creado";
    public static final String ACEPTADO = "aceptado";
    public static final String EN_PREPARACION = "en_preparacion";
    public static final String EN_CAMINO = "en_camino";
    public static final String ENTREGADO = "entregado";
    public static final String CANCELADO = "cancelado";
    public static final String FALLIDO = "fallido";

    private Estados() {
    }
}
