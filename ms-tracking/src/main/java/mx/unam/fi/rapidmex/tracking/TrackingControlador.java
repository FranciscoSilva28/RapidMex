package mx.unam.fi.rapidmex.tracking;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** API REST que consulta app-principal (JSON en snake_case). */
@RestController
@RequestMapping("/api/pedidos/{id}")
public class TrackingControlador {

    private final TrackingRepositorio repo;

    public TrackingControlador(TrackingRepositorio repo) {
        this.repo = repo;
    }

    /** Última posición del pedido; 404 si aún no hay ninguna. */
    @GetMapping("/posicion")
    public ResponseEntity<TrackingRepositorio.Posicion> posicion(@PathVariable String id) {
        return ResponseEntity.of(repo.ultimaPosicion(id));
    }

    @GetMapping("/estados")
    public List<TrackingRepositorio.Estado> estados(@PathVariable String id) {
        return repo.estados(id);
    }

    /** Recorrido completo (hasta 500 puntos), para dibujarlo en el mapa. */
    @GetMapping("/recorrido")
    public List<TrackingRepositorio.Posicion> recorrido(@PathVariable String id,
                                                        @RequestParam(defaultValue = "500") int limite) {
        return repo.recorrido(id, Math.min(Math.max(limite, 1), 500));
    }
}
