package mx.unam.fi.rapidmex.principal.modelo;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;
import java.util.Optional;

@Document("clientes")
public record Cliente(@Id String id, String nombre, String telefono, List<Direccion> direcciones) {

    public Optional<Direccion> direccion(String etiqueta) {
        return direcciones == null ? Optional.empty()
                : direcciones.stream().filter(d -> d.etiqueta().equals(etiqueta)).findFirst();
    }
}
