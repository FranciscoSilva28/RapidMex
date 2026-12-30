package mx.unam.fi.rapidmex.principal.servicio;

import mx.unam.fi.rapidmex.principal.modelo.Cliente;
import mx.unam.fi.rapidmex.principal.modelo.Usuario;
import mx.unam.fi.rapidmex.principal.repositorio.ClienteRepositorio;
import mx.unam.fi.rapidmex.principal.repositorio.UsuarioRepositorio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.text.Normalizer;

/**
 * Crea una cuenta para cada cliente de los datos de prueba que aún no tenga (nombre.apellido@rapidmex.mx).
 * La contraseña común se lee de DEMO_PASSWORD (.env); si no está definida, no se crea nada.
 */
@Component
public class DatosDemo implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatosDemo.class);

    private final ClienteRepositorio clientes;
    private final UsuarioRepositorio usuarios;
    private final PasswordEncoder encoder;
    private final String contrasena;

    public DatosDemo(ClienteRepositorio clientes, UsuarioRepositorio usuarios, PasswordEncoder encoder,
                     @Value("${rapidmex.demo.contrasena:}") String contrasena) {
        this.clientes = clientes;
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.contrasena = contrasena;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (contrasena == null || contrasena.isBlank()) {
            return;
        }
        String hash = null;
        for (Cliente c : clientes.findAll(Sort.by("_id"))) {
            if (usuarios.existsByPerfilId(c.id())) {
                continue;
            }
            hash = hash == null ? encoder.encode(contrasena) : hash;
            String correo = correoDe(c.nombre());
            if (usuarios.existsByCorreo(correo)) {
                correo = c.id().toLowerCase() + "@rapidmex.mx";
            }
            usuarios.insert(new Usuario("USR-" + c.id(), correo, hash, Usuario.ROL_CLIENTE, c.id(), true));
            log.info("Cuenta de prueba creada: {} ({})", correo, c.id());
        }
    }

    static String correoDe(String nombre) {
        String sinAcentos = Normalizer.normalize(nombre, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase();
        String[] partes = sinAcentos.replaceAll("[^a-z ]", "").trim().split("\\s+");
        return (partes.length > 1 ? partes[0] + "." + partes[1] : partes[0]) + "@rapidmex.mx";
    }
}
