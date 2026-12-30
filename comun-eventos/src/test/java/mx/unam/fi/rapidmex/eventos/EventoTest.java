package mx.unam.fi.rapidmex.eventos;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EventoTest {

    @Test
    void conservaLosCamposYLosDatosAlPasarPorElStream() {
        var datos = new DatosPedidoAceptado("CLI-0001", "Ana García López", "REST-0001", "Tacos El Güero", "REP-0001",
                new DatosPedidoAceptado.Destino("Calle 72 #94", 19.4447, -99.1471),
                List.of(new DatosPedidoAceptado.Producto("PLA-0001-03", "Taco de pastor", 3)), 96);
        Evento original = Evento.nuevo("EVT-1", Eventos.PEDIDO_ACEPTADO, "PED-2026-00001",
                Instant.parse("2026-12-22T20:15:03Z"), datos);

        Evento leido = Evento.deCampos(original.aCampos());

        assertThat(leido).isEqualTo(original);
        assertThat(original.datos()).contains("\"cliente_id\":\"CLI-0001\"", "\"platillo_id\":\"PLA-0001-03\"");
        assertThat(leido.datosComo(DatosPedidoAceptado.class)).isEqualTo(datos);
    }
}
