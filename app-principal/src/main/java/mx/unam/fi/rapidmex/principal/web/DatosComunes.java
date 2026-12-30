package mx.unam.fi.rapidmex.principal.web;

import mx.unam.fi.rapidmex.principal.seguridad.UsuarioRmx;
import mx.unam.fi.rapidmex.principal.servicio.CarritoServicio;
import mx.unam.fi.rapidmex.principal.servicio.ErrorNegocio;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletRequest;

/** Datos que usan todas las páginas y manejo común de errores de negocio. */
@ControllerAdvice
public class DatosComunes {

    private final CarritoServicio carritos;

    public DatosComunes(CarritoServicio carritos) {
        this.carritos = carritos;
    }

    @ModelAttribute("articulosCarrito")
    public int articulosCarrito(@AuthenticationPrincipal UsuarioRmx usuario) {
        if (usuario == null || !usuario.esCliente()) {
            return 0;
        }
        try {
            return carritos.articulos(usuario.getPerfilId());
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** Un error de negocio en un POST regresa a la página anterior con el mensaje. */
    @ExceptionHandler(ErrorNegocio.class)
    public String errorNegocio(ErrorNegocio e, HttpServletRequest req, RedirectAttributes ra) {
        ra.addFlashAttribute("error", e.getMessage());
        String anterior = req.getHeader("Referer");
        return "redirect:" + (anterior != null && anterior.startsWith(req.getScheme() + "://" + req.getHeader("Host"))
                ? anterior.substring((req.getScheme() + "://" + req.getHeader("Host")).length()) : "/");
    }
}
