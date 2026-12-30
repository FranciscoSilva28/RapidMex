package mx.unam.fi.rapidmex.principal.servicio;

import org.bson.Document;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

import static org.springframework.data.mongodb.core.query.Criteria.where;

/**
 * Genera identificadores legibles (CLI-0011, PED-2026-00001) a partir del mayor que existe.
 * Dos solicitudes simultáneas pueden calcular el mismo; el índice de _id rechaza la segunda
 * (DuplicateKeyException) y conReintento la repite con el siguiente número.
 */
@Component
public class Identificadores {

    private final MongoTemplate mongo;

    public Identificadores(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public String siguiente(String coleccion, String prefijo, int digitos) {
        Query q = new Query(where("_id").regex("^" + prefijo + "\\d{" + digitos + "}$"))
                .with(Sort.by(Sort.Direction.DESC, "_id")).limit(1);
        q.fields().include("_id");
        Document ultimo = mongo.findOne(q, Document.class, coleccion);
        int n = ultimo == null ? 0 : Integer.parseInt(ultimo.getString("_id").substring(prefijo.length()));
        return prefijo + String.format("%0" + digitos + "d", n + 1);
    }

    public <T> T conReintento(Supplier<T> insercion) {
        for (int intento = 1; ; intento++) {
            try {
                return insercion.get();
            } catch (DuplicateKeyException e) {
                if (intento == 5 || !e.getMessage().contains("_id_")) {
                    throw e;
                }
            }
        }
    }
}
