package mx.unam.fi.rapidmex.principal.config;

import mx.unam.fi.rapidmex.eventos.BusEventos;
import mx.unam.fi.rapidmex.eventos.ConsumidorEventos;
import mx.unam.fi.rapidmex.principal.servicio.ManejadorEventos;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.core.convert.DefaultDbRefResolver;
import org.springframework.data.mongodb.core.convert.DefaultMongoTypeMapper;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
public class Configuracion {

    /** Grupo de consumidores de esta aplicación en el stream eventos:pedidos. */
    public static final String GRUPO = "app-principal";

    /** Igual que el de Spring Boot, pero sin el campo _class: los documentos quedan como en el esquema. */
    @Bean
    MappingMongoConverter mappingMongoConverter(MongoDatabaseFactory fabrica, MongoMappingContext contexto,
                                                MongoCustomConversions conversiones) {
        MappingMongoConverter convertidor = new MappingMongoConverter(new DefaultDbRefResolver(fabrica), contexto);
        convertidor.setCustomConversions(conversiones);
        convertidor.setTypeMapper(new DefaultMongoTypeMapper(null));
        return convertidor;
    }

    @Bean
    BusEventos busEventos(StringRedisTemplate redis, @Value("${rapidmex.eventos.stream:eventos:pedidos}") String stream) {
        return new BusEventos(redis, stream);
    }

    @Bean
    ConsumidorEventos consumidorEventos(StringRedisTemplate redis, BusEventos bus, ManejadorEventos manejador) {
        return new ConsumidorEventos(redis, bus, GRUPO, GRUPO + "-1", manejador);
    }
}
