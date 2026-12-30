package mx.unam.fi.rapidmex.principal.web;

import jakarta.validation.Valid;
import mx.unam.fi.rapidmex.principal.servicio.CuentaServicio;
import mx.unam.fi.rapidmex.principal.servicio.ErrorNegocio;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class CuentaControlador {

    private final CuentaServicio cuentas;

    public CuentaControlador(CuentaServicio cuentas) {
        this.cuentas = cuentas;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/registro")
    public String registro(Model m) {
        m.addAttribute("form", new FormRegistro());
        return "registro";
    }

    @PostMapping("/registro")
    public String registrar(@Valid @ModelAttribute("form") FormRegistro form, BindingResult errores,
                            Model m, RedirectAttributes ra) {
        if (errores.hasErrors()) {
            return "registro";
        }
        try {
            var cliente = cuentas.registrar(form);
            ra.addFlashAttribute("ok", "Cuenta creada (" + cliente.id() + "). Ya puedes iniciar sesión.");
            return "redirect:/login";
        } catch (ErrorNegocio e) {
            m.addAttribute("error", e.getMessage());
            return "registro";
        }
    }
}
