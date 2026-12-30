package mx.unam.fi.rapidmex.principal.web;

import mx.unam.fi.rapidmex.principal.modelo.Restaurante;
import mx.unam.fi.rapidmex.principal.servicio.MenuServicio;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
public class RestauranteControlador {

    private final MenuServicio menus;

    public RestauranteControlador(MenuServicio menus) {
        this.menus = menus;
    }

    @GetMapping("/restaurantes/{id}")
    public String menu(@PathVariable String id, Model m) {
        Restaurante r = menus.restaurante(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Restaurante no encontrado"));
        Map<String, List<Restaurante.Platillo>> secciones = r.menu().stream().collect(Collectors.groupingBy(
                p -> p.categoriaMenu() == null ? "otros" : p.categoriaMenu(), LinkedHashMap::new, Collectors.toList()));
        m.addAttribute("restaurante", r);
        m.addAttribute("secciones", secciones);
        return "restaurante";
    }
}
