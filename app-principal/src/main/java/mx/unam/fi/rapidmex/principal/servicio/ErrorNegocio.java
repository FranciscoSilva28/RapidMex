package mx.unam.fi.rapidmex.principal.servicio;

/** Error que se muestra tal cual al usuario (dato inválido, platillo no disponible, etc.). */
public class ErrorNegocio extends RuntimeException {
    public ErrorNegocio(String mensaje) {
        super(mensaje);
    }
}
