package mx.unam.fi.rapidmex.recomendaciones;

import mx.unam.fi.rapidmex.eventos.BusEventos;
import mx.unam.fi.rapidmex.eventos.ConsumidorEventos;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
public class Configuracion {

    public static final String GRUPO = "ms-recomendaciones";

    @Bean
    BusEventos busEventos(StringRedisTemplate redis, @Value("${rapidmex.eventos.stream:eventos:pedidos}") String stream) {
        return new BusEventos(redis, stream);
    }

    /** Se puede apagar (rapidmex.consumidor.activo=false) para probar el servicio sin leer el stream real. */
    @Bean
    @ConditionalOnProperty(name = "rapidmex.consumidor.activo", havingValue = "true", matchIfMissing = true)
    ConsumidorEventos consumidorEventos(StringRedisTemplate redis, BusEventos bus, Grafo grafo) {
        return new ConsumidorEventos(redis, bus, GRUPO, GRUPO + "-1", (ConsumidorEventos.Manejador) grafo::registrarCompra);
    }
}
