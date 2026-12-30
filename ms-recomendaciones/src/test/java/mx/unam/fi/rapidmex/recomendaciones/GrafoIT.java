package mx.unam.fi.rapidmex.recomendaciones;

import mx.unam.fi.rapidmex.eventos.DatosPedidoAceptado;
import mx.unam.fi.rapidmex.eventos.Evento;
import mx.unam.fi.rapidmex.eventos.Eventos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.neo4j.driver.Driver;
import org.neo4j.driver.Values;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Pruebas contra el Neo4j real. Usa un cliente y un pedido de prueba que borra al final. */
@SpringBootTest(properties = "rapidmex.consumidor.activo=false")
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "NEO4J_PASSWORD", matches = ".+")
class GrafoIT {

    @Autowired Grafo grafo;
    @Autowired Driver neo4j;
    @Autowired MockMvc mvc;

    final String sufijo = UUID.randomUUID().toString().substring(0, 8);
    final String cliente = "CLI-PRUEBA-" + sufijo;
    final String pedido = "PED-PRUEBA-REC-" + sufijo;

    @AfterEach
    void limpia() {
        try (var s = neo4j.session()) {
            s.run("MATCH (n) WHERE n.cliente_id = $c OR n.pedido_id = $p DETACH DELETE n",
                    Values.parameters("c", cliente, "p", pedido)).consume();
        }
    }

    Evento compra() {
        return Evento.nuevo("EVT-" + pedido, Eventos.PEDIDO_ACEPTADO, pedido, Instant.now(),
                new DatosPedidoAceptado(cliente, "Cliente de Prueba", "REST-0001", "Tacos El Güero", "REP-0001",
                        null, List.of(new DatosPedidoAceptado.Producto("PLA-0001-03", "Taco de pastor", 3),
                        new DatosPedidoAceptado.Producto("PLA-0001-05", "Refresco", 1)), 116));
    }

    @Test
    void registrarDosVecesLaMismaCompraNoDuplica() {
        grafo.registrarCompra(compra());
        grafo.registrarCompra(compra());
        try (var s = neo4j.session()) {
            var f = s.run("""
                    MATCH (c:Cliente {cliente_id: $c})-[r:REALIZO]->(o:Pedido {pedido_id: $p})-[i:INCLUYE]->(pl:Platillo)
                    RETURN count(DISTINCT c) AS clientes, count(DISTINCT r) AS realizo, count(i) AS incluye,
                           sum(i.cantidad) AS cantidad""", Values.parameters("c", cliente, "p", pedido)).single();
            assertThat(f.get("clientes").asLong()).isEqualTo(1);
            assertThat(f.get("realizo").asLong()).isEqualTo(1);
            assertThat(f.get("incluye").asLong()).isEqualTo(2);
            assertThat(f.get("cantidad").asLong()).isEqualTo(4);
            long platillos = s.run("MATCH (p:Platillo {platillo_id: 'PLA-0001-03'}) RETURN count(p) AS n").single().get("n").asLong();
            assertThat(platillos).isEqualTo(1);
        }
        assertThat(grafo.comprasDe(cliente)).isEqualTo(1);
    }

    @Test
    void sugierePlatillosDeClientesParecidosQueAunNoHaPedido() throws Exception {
        assertThat(grafo.sugerencias(cliente, 5)).isNotEmpty().allMatch(s -> s.motivo().equals("populares"));

        grafo.registrarCompra(compra());
        var sugerencias = grafo.sugerencias(cliente, 5);
        assertThat(sugerencias).isNotEmpty().hasSizeLessThanOrEqualTo(5)
                .allMatch(s -> s.motivo().equals("similares"))
                .noneMatch(s -> s.platilloId().equals("PLA-0001-03") || s.platilloId().equals("PLA-0001-05"));

        mvc.perform(get("/api/clientes/{id}/sugerencias", cliente)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].platillo_id").exists())
                .andExpect(jsonPath("$[0].restaurante_id").exists())
                .andExpect(jsonPath("$[0].motivo").value("similares"));
    }
}
