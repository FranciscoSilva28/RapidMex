package mx.unam.fi.rapidmex.principal.servicio;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Cobro simulado (los pagos reales están fuera del alcance). Se rechaza toda tarjeta que termine
 * en 0000, para poder demostrar el caso de pago rechazado. Sin tarjeta (reintento automático) se aprueba.
 */
@Component
public class PagoSimulado {

    private static final Logger log = LoggerFactory.getLogger(PagoSimulado.class);

    public boolean cobrar(String pedidoId, int monto, String tarjeta) {
        String digitos = tarjeta == null ? "" : tarjeta.replaceAll("\\D", "");
        boolean aprobado = !digitos.endsWith("0000");
        log.info("Cobro simulado de ${} del pedido {} con tarjeta {}: {}", monto, pedidoId,
                digitos.isEmpty() ? "(reintento)" : "**** " + digitos.substring(Math.max(0, digitos.length() - 4)),
                aprobado ? "aprobado" : "rechazado");
        return aprobado;
    }
}
