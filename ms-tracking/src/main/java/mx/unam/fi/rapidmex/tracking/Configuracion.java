package mx.unam.fi.rapidmex.tracking;

import mx.unam.fi.rapidmex.eventos.BusEventos;
import mx.unam.fi.rapidmex.eventos.ConsumidorEventos;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
public class Configuracion {

    public static final String GRUPO = "ms-tracking";

    @Bean
    BusEventos busEventos(StringRedisTemplate redis, @Value("${rapidmex.eventos.stream:eventos:pedidos}") String stream) {
        return new BusEventos(redis, stream);
    }

    /** Asíncrono: el XACK llega cuando termina el recorrido simulado. */
    /** Se puede apagar (rapidmex.consumidor.activo=false) para probar el servicio sin leer el stream real. */
    @Bean
    @ConditionalOnProperty(name = "rapidmex.consumidor.activo", havingValue = "true", matchIfMissing = true)
    ConsumidorEventos consumidorEventos(StringRedisTemplate redis, BusEventos bus, Simulador simulador) {
        return new ConsumidorEventos(redis, bus, GRUPO, GRUPO + "-1",
                (ConsumidorEventos.ManejadorAsincrono) simulador::manejar);
    }
}
