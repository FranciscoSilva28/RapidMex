package mx.unam.fi.rapidmex.principal;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * RapidMex app-principal: interfaz web, usuarios, menús, carrito, pedidos y pagos.
 * Bases: MongoDB (datos permanentes) y Redis (sesiones, carrito, caché de menús y eventos).
 * @Autor: Silva Castro Francisco Javier
 */
@SpringBootApplication
@EnableScheduling
public class AppPrincipal {

    public static void main(String[] args) {
        SpringApplication.run(AppPrincipal.class, args);
    }
}
