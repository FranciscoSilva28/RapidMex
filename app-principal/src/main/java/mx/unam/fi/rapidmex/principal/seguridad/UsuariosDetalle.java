package mx.unam.fi.rapidmex.principal.seguridad;

import mx.unam.fi.rapidmex.principal.modelo.Cliente;
import mx.unam.fi.rapidmex.principal.modelo.Repartidor;
import mx.unam.fi.rapidmex.principal.modelo.Usuario;
import mx.unam.fi.rapidmex.principal.repositorio.ClienteRepositorio;
import mx.unam.fi.rapidmex.principal.repositorio.RepartidorRepositorio;
import mx.unam.fi.rapidmex.principal.repositorio.UsuarioRepositorio;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Busca la cuenta por correo en MongoDB (índice único usuarios.correo). */
@Service
public class UsuariosDetalle implements UserDetailsService {

    private final UsuarioRepositorio usuarios;
    private final ClienteRepositorio clientes;
    private final RepartidorRepositorio repartidores;

    public UsuariosDetalle(UsuarioRepositorio usuarios, ClienteRepositorio clientes, RepartidorRepositorio repartidores) {
        this.usuarios = usuarios;
        this.clientes = clientes;
        this.repartidores = repartidores;
    }

    @Override
    public UserDetails loadUserByUsername(String correo) {
        Usuario u = usuarios.findByCorreo(correo.trim().toLowerCase())
                .orElseThrow(() -> new UsernameNotFoundException("No existe la cuenta"));
        String nombre = Usuario.ROL_CLIENTE.equals(u.rol())
                ? clientes.findById(u.perfilId()).map(Cliente::nombre).orElse(u.correo())
                : repartidores.findById(u.perfilId()).map(Repartidor::nombre).orElse(u.correo());
        return new UsuarioRmx(u.correo(), u.hashContrasena(), u.rol(), u.perfilId(), nombre, u.activo());
    }
}
