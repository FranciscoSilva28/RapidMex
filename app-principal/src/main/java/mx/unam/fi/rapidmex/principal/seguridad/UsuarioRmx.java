package mx.unam.fi.rapidmex.principal.seguridad;

import mx.unam.fi.rapidmex.principal.modelo.Usuario;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Usuario con sesión iniciada. Se serializa en la sesión de Redis; el hash se borra al autenticar
 * (CredentialsContainer) para que no quede guardado en la sesión.
 */
public class UsuarioRmx implements UserDetails, CredentialsContainer {

    private final String correo;
    private final String rol;
    private final String perfilId;
    private final String nombre;
    private final boolean activo;
    private String hash;

    public UsuarioRmx(String correo, String hash, String rol, String perfilId, String nombre, boolean activo) {
        this.correo = correo;
        this.hash = hash;
        this.rol = rol;
        this.perfilId = perfilId;
        this.nombre = nombre;
        this.activo = activo;
    }

    public String getPerfilId() {
        return perfilId;
    }

    public String getNombre() {
        return nombre;
    }

    public String getRol() {
        return rol;
    }

    public boolean esCliente() {
        return Usuario.ROL_CLIENTE.equals(rol);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + rol.toUpperCase()));
    }

    @Override
    public String getPassword() {
        return hash;
    }

    @Override
    public String getUsername() {
        return correo;
    }

    @Override
    public boolean isEnabled() {
        return activo;
    }

    @Override
    public void eraseCredentials() {
        hash = null;
    }
}
