package mx.unam.fi.rapidmex.tracking;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RutaTest {

    @Test
    void elOrigenEstaAUnosKilometrosYEsElMismoParaElMismoRestaurante() {
        Ruta.Punto destino = new Ruta.Punto(19.4447, -99.1471);
        Ruta.Punto a = Ruta.origen("REST-0001", destino);
        assertThat(Ruta.origen("REST-0001", destino)).isEqualTo(a);
        double grados = Math.hypot(a.latitud() - destino.latitud(), a.longitud() - destino.longitud());
        assertThat(grados).isBetween(0.013, 0.027);
    }

    @Test
    void laRutaTerminaEnElDestino() {
        Ruta.Punto origen = new Ruta.Punto(19.40, -99.10);
        Ruta.Punto destino = new Ruta.Punto(19.45, -99.15);
        List<Ruta.Punto> puntos = Ruta.puntos(origen, destino, 5);
        assertThat(puntos).hasSize(5);
        assertThat(puntos.get(4)).isEqualTo(destino);
        assertThat(puntos.get(0).latitud()).isEqualTo(19.41);
    }
}
