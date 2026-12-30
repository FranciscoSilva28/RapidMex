package mx.unam.fi.rapidmex.principal.web;

import mx.unam.fi.rapidmex.principal.modelo.Estados;
import mx.unam.fi.rapidmex.principal.modelo.Pedido;
import mx.unam.fi.rapidmex.principal.repositorio.PedidoRepositorio;
import mx.unam.fi.rapidmex.principal.repositorio.RepartidorRepositorio;
import mx.unam.fi.rapidmex.principal.seguridad.UsuarioRmx;
import mx.unam.fi.rapidmex.principal.servicio.PedidoServicio;
import mx.unam.fi.rapidmex.principal.servicio.ServiciosExternos;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.LinkedHashMap;
import java.util.Map;

@Controller
@RequestMapping("/pedidos")
public class PedidoControlador {

    private final PedidoServicio servicio;
    private final PedidoRepositorio pedidos;
    private final RepartidorRepositorio repartidores;
    private final ServiciosExternos externos;

    public PedidoControlador(PedidoServicio servicio, PedidoRepositorio pedidos, RepartidorRepositorio repartidores,
                             ServiciosExternos externos) {
        this.servicio = servicio;
        this.pedidos = pedidos;
        this.repartidores = repartidores;
        this.externos = externos;
    }

    @PostMapping
    public String confirmar(@AuthenticationPrincipal UsuarioRmx u, @RequestParam(required = false) String direccion,
                            @RequestParam String tarjeta, RedirectAttributes ra) {
        if (!tarjeta.replaceAll("[\\s-]", "").matches("\\d{16}")) {
            ra.addFlashAttribute("error", "La tarjeta debe tener 16 dígitos");
            return "redirect:/carrito";
        }
        Pedido p = servicio.confirmar(u.getPerfilId(), direccion, tarjeta);
        if (Estados.CANCELADO.equals(p.estado())) {
            ra.addFlashAttribute("error", "El pago fue rechazado y el pedido se canceló.");
        } else {
            ra.addFlashAttribute("ok", "Pago aprobado. Tu pedido " + p.id() + " fue aceptado.");
        }
        return "redirect:/pedidos/" + p.id();
    }

    @GetMapping
    public String historial(@AuthenticationPrincipal UsuarioRmx u, Model m) {
        m.addAttribute("pedidos", pedidos.findByClienteClienteIdOrderByFechaCreacionDesc(u.getPerfilId()));
        return "pedidos";
    }

    @GetMapping("/{id}")
    public String detalle(@AuthenticationPrincipal UsuarioRmx u, @PathVariable String id, Model m) {
        Pedido p = propio(u, id);
        m.addAttribute("pedido", p);
        var d = p.direccionEntrega();
        m.addAttribute("destino", d == null ? null : new double[]{d.latitud(), d.longitud()});
        m.addAttribute("repartidor", p.repartidorId() == null ? null : repartidores.findById(p.repartidorId()).orElse(null));
        return "pedido";
    }

    /** JSON para refrescar la página del pedido: estado en MongoDB y seguimiento de ms-tracking. */
    @GetMapping("/{id}/seguimiento")
    @ResponseBody
    public Map<String, Object> seguimiento(@AuthenticationPrincipal UsuarioRmx u, @PathVariable String id) {
        Pedido p = propio(u, id);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("estado", p.estado());
        if (p.fechaEntrega() != null) {
            r.put("fecha_entrega", p.fechaEntrega());
        }
        boolean conSeguimiento = !Estados.CREADO.equals(p.estado()) && !Estados.CANCELADO.equals(p.estado());
        var s = conSeguimiento ? externos.seguimiento(id) : null;
        r.put("tracking_disponible", s != null && s.disponible());
        r.put("posicion", s == null ? null : s.posicion());
        r.put("estados", s == null ? java.util.List.of() : s.estados());
        r.put("recorrido", s == null ? java.util.List.of()
                : s.recorrido().stream().map(x -> new double[]{x.latitud(), x.longitud()}).toList());
        return r;
    }

    private Pedido propio(UsuarioRmx u, String id) {
        return pedidos.findById(id).filter(p -> p.cliente().clienteId().equals(u.getPerfilId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido no encontrado"));
    }
}
