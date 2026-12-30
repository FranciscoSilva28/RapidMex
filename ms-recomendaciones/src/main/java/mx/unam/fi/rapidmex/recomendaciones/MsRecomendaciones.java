package mx.unam.fi.rapidmex.recomendaciones;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * RapidMex ms-recomendaciones: recibe pedido.aceptado, agrega la compra al grafo de Neo4j (MERGE) y
 * sugiere platillos que pidieron clientes con gustos parecidos.
 * @Autor: Silva Castro Francisco Javier
 */
@SpringBootApplication
public class MsRecomendaciones {
    public static void main(String[] args) {
        SpringApplication.run(MsRecomendaciones.class, args);
    }
}
