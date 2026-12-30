package mx.unam.fi.rapidmex.principal.web;

import jakarta.validation.Valid;
import mx.unam.fi.rapidmex.principal.repositorio.ClienteRepositorio;
import mx.unam.fi.rapidmex.principal.seguridad.UsuarioRmx;
import mx.unam.fi.rapidmex.principal.servicio.CuentaServicio;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/perfil")
public class PerfilControlador {

    private final ClienteRepositorio clientes;
    private final CuentaServicio cuentas;

    public PerfilControlador(ClienteRepositorio clientes, CuentaServicio cuentas) {
        this.clientes = clientes;
        this.cuentas = cuentas;
    }

    @GetMapping
    public String perfil(@AuthenticationPrincipal UsuarioRmx u, Model m) {
        m.addAttribute("cliente", clientes.findById(u.getPerfilId()).orElseThrow());
        if (!m.containsAttribute("form")) {
            m.addAttribute("form", new FormDireccion());
        }
        return "perfil";
    }

    @PostMapping("/direcciones")
    public String agregar(@AuthenticationPrincipal UsuarioRmx u, @Valid @ModelAttribute("form") FormDireccion form,
                          BindingResult errores, Model m, RedirectAttributes ra) {
        if (errores.hasErrors()) {
            m.addAttribute("cliente", clientes.findById(u.getPerfilId()).orElseThrow());
            return "perfil";
        }
        cuentas.agregarDireccion(u.getPerfilId(), form.aDireccion());
        ra.addFlashAttribute("ok", "Dirección agregada");
        return "redirect:/perfil";
    }

    @PostMapping("/direcciones/quitar")
    public String quitar(@AuthenticationPrincipal UsuarioRmx u, @RequestParam String etiqueta, RedirectAttributes ra) {
        cuentas.quitarDireccion(u.getPerfilId(), etiqueta);
        ra.addFlashAttribute("ok", "Dirección eliminada");
        return "redirect:/perfil";
    }
}
