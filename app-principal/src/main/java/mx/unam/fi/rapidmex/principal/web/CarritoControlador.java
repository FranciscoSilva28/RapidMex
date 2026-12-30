package mx.unam.fi.rapidmex.principal.web;

import mx.unam.fi.rapidmex.principal.repositorio.ClienteRepositorio;
import mx.unam.fi.rapidmex.principal.seguridad.UsuarioRmx;
import mx.unam.fi.rapidmex.principal.servicio.CarritoServicio;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/carrito")
public class CarritoControlador {

    private final CarritoServicio carritos;
    private final ClienteRepositorio clientes;

    public CarritoControlador(CarritoServicio carritos, ClienteRepositorio clientes) {
        this.carritos = carritos;
        this.clientes = clientes;
    }

    @GetMapping
    public String ver(@AuthenticationPrincipal UsuarioRmx u, Model m) {
        m.addAttribute("carrito", carritos.ver(u.getPerfilId()));
        m.addAttribute("cliente", clientes.findById(u.getPerfilId()).orElseThrow());
        return "carrito";
    }

    @PostMapping("/agregar")
    public String agregar(@AuthenticationPrincipal UsuarioRmx u, @RequestParam String platilloId,
                          @RequestParam(defaultValue = "1") int cantidad, RedirectAttributes ra) {
        boolean reemplazado = carritos.agregar(u.getPerfilId(), platilloId, cantidad);
        ra.addFlashAttribute("ok", reemplazado
                ? "Agregado. Se vació el carrito anterior porque era de otro restaurante."
                : "Agregado al carrito.");
        return "redirect:/restaurantes/" + CarritoServicio.restauranteDe(platilloId);
    }

    @PostMapping("/cambiar")
    public String cambiar(@AuthenticationPrincipal UsuarioRmx u, @RequestParam String platilloId,
                          @RequestParam int cantidad) {
        carritos.cambiar(u.getPerfilId(), platilloId, cantidad);
        return "redirect:/carrito";
    }

    @PostMapping("/quitar")
    public String quitar(@AuthenticationPrincipal UsuarioRmx u, @RequestParam String platilloId) {
        carritos.quitar(u.getPerfilId(), platilloId);
        return "redirect:/carrito";
    }

    @PostMapping("/vaciar")
    public String vaciar(@AuthenticationPrincipal UsuarioRmx u) {
        carritos.vaciar(u.getPerfilId());
        return "redirect:/carrito";
    }
}
