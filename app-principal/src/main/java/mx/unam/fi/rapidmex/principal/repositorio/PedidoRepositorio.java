package mx.unam.fi.rapidmex.principal.repositorio;

import mx.unam.fi.rapidmex.principal.modelo.Pedido;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface PedidoRepositorio extends MongoRepository<Pedido, String> {
    /** Historial del cliente: usa el índice { cliente.cliente_id: 1, fecha_creacion: -1 }. */
    List<Pedido> findByClienteClienteIdOrderByFechaCreacionDesc(String clienteId);
}
