package mx.unam.fi.rapidmex.principal.web;

import mx.unam.fi.rapidmex.principal.seguridad.UsuarioRmx;
import mx.unam.fi.rapidmex.principal.servicio.MenuServicio;
import mx.unam.fi.rapidmex.principal.servicio.ServiciosExternos;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class InicioControlador {

    private final MenuServicio menus;
    private final ServiciosExternos externos;

    public InicioControlador(MenuServicio menus, ServiciosExternos externos) {
        this.menus = menus;
        this.externos = externos;
    }

    @GetMapping("/")
    public String inicio(@RequestParam(required = false) String categoria, @RequestParam(required = false) String q,
                         @AuthenticationPrincipal UsuarioRmx usuario, Model m) {
        m.addAttribute("restaurantes", menus.buscar(categoria, q));
        m.addAttribute("categorias", menus.categorias());
        m.addAttribute("categoria", categoria);
        m.addAttribute("q", q);
        if (usuario != null && usuario.esCliente()) {
            var sugerencias = externos.sugerencias(usuario.getPerfilId());
            m.addAttribute("recomendacionesDisponibles", sugerencias.isPresent());
            m.addAttribute("sugerencias", sugerencias.orElse(java.util.List.of()));
        }
        return "inicio";
    }
}
