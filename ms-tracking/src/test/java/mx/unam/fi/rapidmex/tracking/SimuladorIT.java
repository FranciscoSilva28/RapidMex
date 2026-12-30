package mx.unam.fi.rapidmex.tracking;

import com.datastax.oss.driver.api.core.CqlSession;
import mx.unam.fi.rapidmex.eventos.DatosPedidoAceptado;
import mx.unam.fi.rapidmex.eventos.DatosPedidoEntregado;
import mx.unam.fi.rapidmex.eventos.Evento;
import mx.unam.fi.rapidmex.eventos.Eventos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas contra Cassandra y Redis reales, con un recorrido corto (5 puntos cada 50 ms).
 * El consumidor está apagado: se llama al simulador directamente con un pedido de prueba, y la entrega se
 * publica en un stream de prueba para que app-principal (si está corriendo) no la reciba.
 */
@SpringBootTest(properties = {"rapidmex.consumidor.activo=false", "rapidmex.eventos.stream=" + SimuladorIT.STREAM, "rapidmex.simulacion.preparacion=100ms",
        "rapidmex.simulacion.salida=100ms", "rapidmex.simulacion.intervalo=50ms", "rapidmex.simulacion.puntos=5"})
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "REDIS_PASSWORD", matches = ".+")
class SimuladorIT {

    static final String STREAM = "prueba:tracking:eventos";

    @Autowired Simulador simulador;
    @Autowired TrackingRepositorio repo;
    @Autowired CqlSession cql;
    @Autowired StringRedisTemplate redis;
    @Autowired MockMvc mvc;

    final String pedido = "PED-PRUEBA-TRK-" + UUID.randomUUID().toString().substring(0, 8);
    final DatosPedidoAceptado.Destino destino = new DatosPedidoAceptado.Destino("Av. Universidad 3000", 19.3326, -99.1840);

    Evento aceptado() {
        return Evento.nuevo("EVT-" + pedido, Eventos.PEDIDO_ACEPTADO, pedido, Instant.now(),
                new DatosPedidoAceptado("CLI-0001", "Ana García López", "REST-0001", "Tacos El Güero", "REP-0003",
                        destino, List.of(new DatosPedidoAceptado.Producto("PLA-0001-03", "Taco de pastor", 3)), 96));
    }

    @AfterEach
    void limpia() {
        cql.execute("DELETE FROM tracking.posiciones_por_pedido WHERE pedido_id = ?", pedido);
        cql.execute("DELETE FROM tracking.estados_por_pedido WHERE pedido_id = ?", pedido);
        redis.delete(STREAM);
    }

    @Test
    void simulaElRecorridoGuardaEnCassandraYPublicaLaEntrega() throws Exception {
        simulador.manejar(aceptado()).get(10, TimeUnit.SECONDS);

        assertThat(repo.estados(pedido)).extracting(TrackingRepositorio.Estado::estado)
                .containsExactly("aceptado", "en_preparacion", "en_camino", "entregado");
        var recorrido = repo.recorrido(pedido, 100);
        assertThat(recorrido).hasSize(6);   // origen + 5 puntos
        var ultima = repo.ultimaPosicion(pedido).orElseThrow();
        assertThat(ultima.latitud()).isEqualTo(destino.latitud());
        assertThat(ultima.longitud()).isEqualTo(destino.longitud());
        assertThat(ultima.repartidorId()).isEqualTo("REP-0003");

        var eventos = entregados();
        assertThat(eventos).hasSize(1);
        Evento e = Evento.deCampos(campos(eventos.get(0)));
        assertThat(e.eventoId()).isEqualTo("EVT-" + pedido + "-entregado");
        assertThat(e.datosComo(DatosPedidoEntregado.class).repartidorId()).isEqualTo("REP-0003");

        mvc.perform(get("/api/pedidos/{id}/posicion", pedido)).andExpect(status().isOk())
                .andExpect(jsonPath("$.repartidor_id").value("REP-0003"))
                .andExpect(jsonPath("$.latitud").value(destino.latitud()));
        mvc.perform(get("/api/pedidos/{id}/estados", pedido)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].estado").value("aceptado"))
                .andExpect(jsonPath("$[3].estado").value("entregado"));
        mvc.perform(get("/api/pedidos/{id}/posicion", "PED-NO-EXISTE")).andExpect(status().isNotFound());
    }

    @Test
    void siSeReanudaNoRepiteEstadosYSiYaSeEntregoSoloRepublica() throws Exception {
        Instant antes = Instant.now().minusSeconds(60);
        repo.guardarEstado(pedido, "aceptado", "REP-0003", antes);
        repo.guardarEstado(pedido, "en_preparacion", "REP-0003", antes.plusSeconds(5));

        simulador.manejar(aceptado()).get(10, TimeUnit.SECONDS);
        assertThat(repo.estados(pedido)).extracting(TrackingRepositorio.Estado::estado)
                .containsExactly("aceptado", "en_preparacion", "en_camino", "entregado");

        int posiciones = repo.recorrido(pedido, 100).size();
        simulador.manejar(aceptado()).get(10, TimeUnit.SECONDS);
        assertThat(repo.estados(pedido)).hasSize(4);
        assertThat(repo.recorrido(pedido, 100)).hasSize(posiciones);
        assertThat(entregados()).hasSize(2);   // mismo evento_id; app-principal ignora el repetido
    }

    private List<MapRecord<String, Object, Object>> entregados() {
        var todos = redis.opsForStream().range(STREAM, Range.unbounded());
        return todos == null ? List.of() : todos.stream()
                .filter(r -> pedido.equals(String.valueOf(r.getValue().get("pedido_id")))).toList();
    }

    private static java.util.Map<String, String> campos(MapRecord<String, Object, Object> r) {
        java.util.Map<String, String> m = new java.util.HashMap<>();
        r.getValue().forEach((k, v) -> m.put(String.valueOf(k), String.valueOf(v)));
        return m;
    }
}
