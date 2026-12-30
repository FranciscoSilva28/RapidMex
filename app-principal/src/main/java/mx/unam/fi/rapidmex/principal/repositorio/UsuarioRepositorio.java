package mx.unam.fi.rapidmex.principal.repositorio;

import mx.unam.fi.rapidmex.principal.modelo.Usuario;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface UsuarioRepositorio extends MongoRepository<Usuario, String> {
    Optional<Usuario> findByCorreo(String correo);

    boolean existsByCorreo(String correo);

    boolean existsByPerfilId(String perfilId);
}
