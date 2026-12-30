package mx.unam.fi.rapidmex.principal.servicio;

import mx.unam.fi.rapidmex.principal.modelo.Cliente;
import mx.unam.fi.rapidmex.principal.modelo.Direccion;
import mx.unam.fi.rapidmex.principal.modelo.Usuario;
import mx.unam.fi.rapidmex.principal.repositorio.ClienteRepositorio;
import mx.unam.fi.rapidmex.principal.repositorio.UsuarioRepositorio;
import mx.unam.fi.rapidmex.principal.web.FormRegistro;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

/** Registro de clientes y manejo de sus direcciones. */
@Service
public class CuentaServicio {

    private static final Logger log = LoggerFactory.getLogger(CuentaServicio.class);

    private final UsuarioRepositorio usuarios;
    private final ClienteRepositorio clientes;
    private final MongoTemplate mongo;
    private final Identificadores ids;
    private final PasswordEncoder encoder;

    public CuentaServicio(UsuarioRepositorio usuarios, ClienteRepositorio clientes, MongoTemplate mongo,
                          Identificadores ids, PasswordEncoder encoder) {
        this.usuarios = usuarios;
        this.clientes = clientes;
        this.mongo = mongo;
        this.ids = ids;
        this.encoder = encoder;
    }

    /** Crea el cliente y su cuenta. Si la cuenta falla (correo repetido), borra el cliente. */
    public Cliente registrar(FormRegistro f) {
        String correo = f.getCorreo().trim().toLowerCase();
        if (usuarios.existsByCorreo(correo)) {
            throw new ErrorNegocio("Ya existe una cuenta con ese correo");
        }
        String telefono = f.getTelefono() == null || f.getTelefono().isBlank() ? null : f.getTelefono().trim();
        Direccion direccion = new Direccion(f.getEtiqueta().trim(), f.getDireccion().trim(), f.getLatitud(), f.getLongitud());
        Cliente cliente = ids.conReintento(() -> clientes.insert(new Cliente(ids.siguiente("clientes", "CLI-", 4),
                f.getNombre().trim(), telefono, List.of(direccion))));
        try {
            usuarios.insert(new Usuario("USR-" + cliente.id(), correo, encoder.encode(f.getContrasena()),
                    Usuario.ROL_CLIENTE, cliente.id(), true));
        } catch (DuplicateKeyException e) {
            clientes.deleteById(cliente.id());
            throw new ErrorNegocio("Ya existe una cuenta con ese correo");
        }
        log.info("Cliente {} registrado", cliente.id());
        return cliente;
    }

    public void agregarDireccion(String clienteId, Direccion d) {
        var r = mongo.updateFirst(query(where("_id").is(clienteId).and("direcciones.etiqueta").ne(d.etiqueta())),
                new Update().push("direcciones", d), Cliente.class);
        if (r.getModifiedCount() == 0) {
            throw new ErrorNegocio("Ya tienes una dirección con la etiqueta \"" + d.etiqueta() + "\"");
        }
    }

    /** Quita una dirección siempre que quede al menos otra. */
    public void quitarDireccion(String clienteId, String etiqueta) {
        var r = mongo.updateFirst(query(where("_id").is(clienteId).and("direcciones.1").exists(true)),
                new Update().pull("direcciones", query(where("etiqueta").is(etiqueta)).getQueryObject()), Cliente.class);
        if (r.getModifiedCount() == 0) {
            throw new ErrorNegocio("Debes conservar al menos una dirección");
        }
    }
}
