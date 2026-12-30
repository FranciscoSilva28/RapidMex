package mx.unam.fi.rapidmex.principal;

import mx.unam.fi.rapidmex.principal.servicio.CarritoServicio;
import mx.unam.fi.rapidmex.principal.servicio.ErrorNegocio;
import mx.unam.fi.rapidmex.principal.servicio.PagoSimulado;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pruebas sin bases de datos. */
class UnitariosTest {

    @Test
    void elRestauranteSeObtieneDelPlatilloId() {
        assertThat(CarritoServicio.restauranteDe("PLA-0001-03")).isEqualTo("REST-0001");
        assertThat(CarritoServicio.restauranteDe("PLA-0010-12")).isEqualTo("REST-0010");
        assertThatThrownBy(() -> CarritoServicio.restauranteDe("REST-0001")).isInstanceOf(ErrorNegocio.class);
    }

    @Test
    void elPagoSimuladoRechazaTarjetasQueTerminanEn0000() {
        PagoSimulado pagos = new PagoSimulado();
        assertThat(pagos.cobrar("PED-X", 96, "4111 1111 1111 1111")).isTrue();
        assertThat(pagos.cobrar("PED-X", 96, "4111-1111-1111-0000")).isFalse();
        assertThat(pagos.cobrar("PED-X", 96, null)).isTrue();
    }
}
