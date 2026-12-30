package mx.unam.fi.rapidmex.tracking;

import java.util.ArrayList;
import java.util.List;

/**
 * Ruta simulada en línea recta (las rutas reales están fuera del alcance). El restaurante no tiene
 * coordenadas en MongoDB, así que el origen se calcula a unos 2 km del destino, en una dirección
 * que depende del restaurante: el mismo restaurante sale siempre del mismo lado.
 */
public final class Ruta {

    public record Punto(double latitud, double longitud) {
    }

    static final Punto CENTRO_CDMX = new Punto(19.4326, -99.1332);

    private Ruta() {
    }

    public static Punto origen(String restauranteId, Punto destino) {
        int h = restauranteId == null ? 0 : Math.abs(restauranteId.hashCode());
        double angulo = Math.toRadians(h % 360);
        double distancia = 0.014 + (h % 7) * 0.002;   // grados: de ~1.5 a ~2.9 km
        return new Punto(destino.latitud() + distancia * Math.sin(angulo),
                destino.longitud() + distancia * Math.cos(angulo));
    }

    /** n puntos desde el origen (sin incluirlo) hasta el destino (incluido). */
    public static List<Punto> puntos(Punto origen, Punto destino, int n) {
        List<Punto> r = new ArrayList<>(n);
        for (int i = 1; i <= n; i++) {
            double t = (double) i / n;
            r.add(new Punto(redondear(origen.latitud() + (destino.latitud() - origen.latitud()) * t),
                    redondear(origen.longitud() + (destino.longitud() - origen.longitud()) * t)));
        }
        return r;
    }

    private static double redondear(double v) {
        return Math.round(v * 1_000_000d) / 1_000_000d;
    }
}
