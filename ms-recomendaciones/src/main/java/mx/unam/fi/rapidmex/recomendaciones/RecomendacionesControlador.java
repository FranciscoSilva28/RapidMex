package mx.unam.fi.rapidmex.recomendaciones;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** API REST que consulta app-principal (JSON en snake_case). */
@RestController
public class RecomendacionesControlador {

    private final Grafo grafo;

    public RecomendacionesControlador(Grafo grafo) {
        this.grafo = grafo;
    }

    @GetMapping("/api/clientes/{id}/sugerencias")
    public List<Grafo.Sugerencia> sugerencias(@PathVariable String id, @RequestParam(defaultValue = "5") int limite) {
        return grafo.sugerencias(id, Math.min(Math.max(limite, 1), 20));
    }
}
