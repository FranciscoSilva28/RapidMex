package mx.unam.fi.rapidmex.tracking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * RapidMex ms-tracking: recibe pedido.aceptado, simula el recorrido del repartidor, guarda cada posición
 * y cada cambio de estado en Cassandra y, al terminar, publica pedido.entregado.
 * @Autor: Silva Castro Francisco Javier
 */
@SpringBootApplication
public class MsTracking {
    public static void main(String[] args) {
        SpringApplication.run(MsTracking.class, args);
    }
}
