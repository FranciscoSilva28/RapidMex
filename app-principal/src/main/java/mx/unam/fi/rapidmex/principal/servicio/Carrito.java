package mx.unam.fi.rapidmex.principal.servicio;

import mx.unam.fi.rapidmex.principal.modelo.Restaurante;

import java.util.List;

/** Vista del carrito: lo guardado en Redis más nombres y precios del menú. */
public record Carrito(Restaurante restaurante, List<Linea> lineas, int subtotal, int costoEnvio, int total) {

    public record Linea(Restaurante.Platillo platillo, int cantidad) {
        public int importe() {
            return platillo.precio() * cantidad;
        }
    }

    public static Carrito vacio() {
        return new Carrito(null, List.of(), 0, 0, 0);
    }

    public boolean estaVacio() {
        return lineas.isEmpty();
    }

    public int articulos() {
        return lineas.stream().mapToInt(Linea::cantidad).sum();
    }
}
