package mx.unam.fi.rapidmex.principal.repositorio;

import mx.unam.fi.rapidmex.principal.modelo.Cliente;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ClienteRepositorio extends MongoRepository<Cliente, String> {
}
