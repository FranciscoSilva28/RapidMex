package mx.unam.fi.rapidmex.principal.repositorio;

import mx.unam.fi.rapidmex.principal.modelo.Restaurante;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface RestauranteRepositorio extends MongoRepository<Restaurante, String> {
}
