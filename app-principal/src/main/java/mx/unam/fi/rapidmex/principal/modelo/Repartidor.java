package mx.unam.fi.rapidmex.principal.modelo;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("repartidores")
public record Repartidor(@Id String id, String nombre, Vehiculo vehiculo, boolean disponible) {

    public record Vehiculo(String tipo, String placa) {
    }
}
