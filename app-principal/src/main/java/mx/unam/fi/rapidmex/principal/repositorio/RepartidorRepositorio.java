package mx.unam.fi.rapidmex.principal.repositorio;

import mx.unam.fi.rapidmex.principal.modelo.Repartidor;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface RepartidorRepositorio extends MongoRepository<Repartidor, String> {
}
