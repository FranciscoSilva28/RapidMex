package mx.unam.fi.rapidmex.principal.modelo;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

/** Cuenta para iniciar sesión. perfil_id apunta al _id del cliente o del repartidor. */
@Document("usuarios")
public record Usuario(@Id String id,
                      String correo,
                      @Field("hash_contrasena") String hashContrasena,
                      String rol,
                      @Field("perfil_id") String perfilId,
                      boolean activo) {

    public static final String ROL_CLIENTE = "cliente";
    public static final String ROL_REPARTIDOR = "repartidor";
}
