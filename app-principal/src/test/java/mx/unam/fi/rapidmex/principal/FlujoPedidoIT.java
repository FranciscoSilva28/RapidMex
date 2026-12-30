package mx.unam.fi.rapidmex.principal;

import mx.unam.fi.rapidmex.eventos.BusEventos;
import mx.unam.fi.rapidmex.eventos.DatosPedidoEntregado;
import mx.unam.fi.rapidmex.eventos.Evento;
import mx.unam.fi.rapidmex.eventos.Eventos;
import mx.unam.fi.rapidmex.principal.modelo.Estados;
import mx.unam.fi.rapidmex.principal.modelo.Pedido;
import mx.unam.fi.rapidmex.principal.modelo.Repartidor;
import mx.unam.fi.rapidmex.principal.repositorio.ClienteRepositorio;
import mx.unam.fi.rapidmex.principal.repositorio.PedidoRepositorio;
import mx.unam.fi.rapidmex.principal.repositorio.RepartidorRepositorio;
import mx.unam.fi.rapidmex.principal.repositorio.UsuarioRepositorio;
import mx.unam.fi.rapidmex.principal.seguridad.UsuarioRmx;
import mx.unam.fi.rapidmex.principal.servicio.Carrito;
import mx.unam.fi.rapidmex.principal.servicio.CarritoServicio;
import mx.unam.fi.rapidmex.principal.servicio.CuentaServicio;
import mx.unam.fi.rapidmex.principal.servicio.PedidoServicio;
import mx.unam.fi.rapidmex.principal.web.FormRegistro;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Range;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de integración contra las bases reales de docker compose (MongoDB y Redis).
 * Se ejecutan solo si están las variables de .env; cada prueba crea su propio cliente y lo borra al final,
 * junto con sus pedidos. Los eventos van a un stream de prueba: si fueran a eventos:pedidos, ms-tracking y
 * ms-recomendaciones (si están corriendo) guardarían en Cassandra y Neo4j un pedido que luego se borra.
 */
@SpringBootTest(properties = "rapidmex.eventos.stream=" + FlujoPedidoIT.STREAM)
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "MONGO_APP_PASSWORD", matches = ".+")
class FlujoPedidoIT {

    static final String TARJETA = "4111 1111 1111 1111";
    static final String STREAM = "prueba:eventos:pedidos";

    @Autowired CuentaServicio cuentas;
    @Autowired CarritoServicio carritos;
    @Autowired PedidoServicio pedidos;
    @Autowired PedidoRepositorio repoPedidos;
    @Autowired ClienteRepositorio clientes;
    @Autowired UsuarioRepositorio usuarios;
    @Autowired RepartidorRepositorio repartidores;
    @Autowired MongoTemplate mongo;
    @Autowired StringRedisTemplate redis;
    @Autowired BusEventos bus;
    @Autowired MockMvc mvc;

    String clienteId;
    final List<Pedido> creados = new ArrayList<>();

    @BeforeEach
    void creaCliente() {
        FormRegistro f = new FormRegistro();
        f.setNombre("Cliente de Prueba");
        f.setCorreo("prueba-" + UUID.randomUUID() + "@rapidmex.test");
        f.setContrasena("contrasena-de-prueba");
        f.setDireccion("Av. Universidad 3000, Ciudad Universitaria, CDMX");
        f.setLatitud(19.3326);
        f.setLongitud(-99.1840);
        clienteId = cuentas.registrar(f).id();
    }

    @AfterEach
    void limpia() {
        for (Pedido p : creados) {
            Pedido actual = repoPedidos.findById(p.id()).orElse(p);
            if (actual.repartidorId() != null && !Estados.ENTREGADO.equals(actual.estado())) {
                mongo.updateFirst(new org.springframework.data.mongodb.core.query.Query(
                                org.springframework.data.mongodb.core.query.Criteria.where("_id").is(actual.repartidorId())),
                        new org.springframework.data.mongodb.core.query.Update().set("disponible", true), Repartidor.class);
            }
            repoPedidos.deleteById(p.id());
        }
        redis.delete(STREAM);
        redis.delete(CarritoServicio.llave(clienteId));
        usuarios.deleteById("USR-" + clienteId);
        clientes.deleteById(clienteId);
    }

    @Test
    void unPedidoPagadoQuedaAceptadoConSuEventoYSeEntrega() throws Exception {
        carritos.agregar(clienteId, "PLA-0001-03", 3);
        carritos.agregar(clienteId, "PLA-0001-05", 1);
        Carrito c = carritos.ver(clienteId);
        assertThat(c.subtotal()).isEqualTo(86);
        assertThat(c.total()).isEqualTo(116);
        assertThat(redis.getExpire(CarritoServicio.llave(clienteId))).isBetween(1L, 86_400L);
        assertThat(redis.getExpire("menu:REST-0001")).isBetween(1L, 600L);

        Pedido p = pedidos.confirmar(clienteId, "casa", TARJETA);
        creados.add(p);
        assertThat(p.estado()).isEqualTo(Estados.ACEPTADO);
        assertThat(p.pago().estado()).isEqualTo("aprobado");
        assertThat(p.pago().monto()).isEqualTo(116);
        assertThat(p.evento().tipo()).isEqualTo(Eventos.PEDIDO_ACEPTADO);
        assertThat(repoPedidos.findById(p.id()).orElseThrow().evento().publicado()).isTrue();
        assertThat(redis.hasKey(CarritoServicio.llave(clienteId))).isFalse();

        var eventos = eventosDe(List.of(p.id()));
        assertThat(eventos).hasSize(1);
        assertThat(eventos.get(0).getValue()).containsEntry("tipo", Eventos.PEDIDO_ACEPTADO)
                .containsEntry("evento_id", p.evento().eventoId());

        // Cobrar otra vez el mismo pedido no cambia nada (filtro estado: creado)
        Pedido otraVez = pedidos.cobrar(p.id(), TARJETA);
        assertThat(otraVez.pago()).isEqualTo(repoPedidos.findById(p.id()).orElseThrow().pago());
        assertThat(otraVez.evento().eventoId()).isEqualTo(p.evento().eventoId());
        assertThat(eventosDe(List.of(p.id()))).hasSize(1);

        // ms-tracking publicaría pedido.entregado; aquí se publica a mano
        Instant ahora = Instant.now();
        bus.publicar(Evento.nuevo("EVT-prueba-" + UUID.randomUUID(), Eventos.PEDIDO_ENTREGADO, p.id(), ahora,
                new DatosPedidoEntregado(p.repartidorId(), ahora)));
        Pedido entregado = esperarEstado(p.id(), Estados.ENTREGADO);
        assertThat(entregado.fechaEntrega()).isNotNull();
        if (p.repartidorId() != null) {
            assertThat(repartidores.findById(p.repartidorId()).orElseThrow().disponible()).isTrue();
        }
    }

    @Test
    void unPagoRechazadoCancelaElPedidoSinEvento() {
        long disponibles = mongo.count(new org.springframework.data.mongodb.core.query.Query(
                org.springframework.data.mongodb.core.query.Criteria.where("disponible").is(true)), Repartidor.class);
        carritos.agregar(clienteId, "PLA-0002-01", 1);

        Pedido p = pedidos.confirmar(clienteId, "casa", "4111 1111 1111 0000");
        creados.add(p);

        assertThat(p.estado()).isEqualTo(Estados.CANCELADO);
        assertThat(p.pago().estado()).isEqualTo("rechazado");
        assertThat(p.evento()).isNull();
        assertThat(p.repartidorId()).isNull();
        assertThat(eventosDe(List.of(p.id()))).isEmpty();
        assertThat(mongo.count(new org.springframework.data.mongodb.core.query.Query(
                org.springframework.data.mongodb.core.query.Criteria.where("disponible").is(true)), Repartidor.class))
                .isEqualTo(disponibles);
    }

    @Test
    void elCarritoSoloTieneUnRestaurante() {
        assertThat(carritos.agregar(clienteId, "PLA-0001-03", 2)).isFalse();
        assertThat(carritos.agregar(clienteId, "PLA-0002-01", 1)).isTrue();
        Carrito c = carritos.ver(clienteId);
        assertThat(c.restaurante().id()).isEqualTo("REST-0002");
        assertThat(c.lineas()).hasSize(1);
    }

    @Test
    void elValidadorDeMongoRechazaUnPedidoInvalido() {
        Document invalido = new Document("_id", "PED-PRUEBA-INVALIDO").append("estado", "inventado")
                .append("fecha_creacion", new java.util.Date());
        assertThatThrownBy(() -> mongo.insert(invalido, "pedidos")).hasStackTraceContaining("Document failed validation");
    }

    @Test
    void lasPaginasRespondenYProtegenLoPrivado() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Tacos El Güero")));
        mvc.perform(get("/restaurantes/REST-0001")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Taco de pastor")));
        mvc.perform(get("/carrito")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));

        var yo = new UsuarioRmx("x@rapidmex.test", null, "cliente", clienteId, "Cliente de Prueba", true);
        mvc.perform(get("/carrito").with(user(yo))).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Tu carrito está vacío")));
        mvc.perform(get("/pedidos/PED-2025-00003").with(user(yo))).andExpect(status().isNotFound());
    }

    private List<MapRecord<String, Object, Object>> eventosDe(List<String> pedidoIds) {
        List<MapRecord<String, Object, Object>> todos = redis.opsForStream().range(STREAM, Range.unbounded());
        return todos == null ? List.of()
                : todos.stream().filter(r -> pedidoIds.contains(String.valueOf(r.getValue().get("pedido_id")))).toList();
    }

    private Pedido esperarEstado(String id, String estado) throws InterruptedException {
        for (int i = 0; i < 50; i++) {
            Pedido p = repoPedidos.findById(id).orElseThrow();
            if (estado.equals(p.estado())) {
                return p;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("El pedido " + id + " no llegó a " + estado);
    }
}
