package mx.unam.fi.rapidmex.principal.modelo;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.util.List;
import java.util.Optional;

/** Restaurante con su menú embebido (también se guarda como JSON en la caché menu:{restaurante_id}). */
@Document("restaurantes")
public record Restaurante(@Id String id,
                          String nombre,
                          Categoria categoria,
                          Double calificacion,
                          boolean activo,
                          Ubicacion direccion,
                          List<Platillo> menu) {

    public record Categoria(String clave, String nombre) {
    }

    public record Ubicacion(String calle, String colonia, String ciudad) {
    }

    public record Platillo(@Field("platillo_id") String platilloId,
                           String nombre,
                           String descripcion,
                           int precio,
                           @Field("categoria_menu") String categoriaMenu,
                           boolean disponible) {
    }

    public Optional<Platillo> platillo(String platilloId) {
        return menu == null ? Optional.empty()
                : menu.stream().filter(p -> p.platilloId().equals(platilloId)).findFirst();
    }
}
