package pe.com.eclipsesuites.controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pe.com.eclipsesuites.entity.EstadoExtensionReserva;
import pe.com.eclipsesuites.entity.EstadoReserva;
import pe.com.eclipsesuites.service.IReservaService;

import java.util.LinkedHashMap;
import java.util.Map;

@Controller
@RequestMapping("/recepcion/reservas")
@RequiredArgsConstructor
public class RecepcionReservaController {

    private final IReservaService reservaService;

    @GetMapping
    public String pendientes(Model model) {
        model.addAttribute("reservas", reservaService.listarReservasPendientes());
        model.addAttribute("reservasCheckIn", reservaService.listarReservasPendientesCheckIn());
        model.addAttribute("extensionesPendientes", reservaService.listarExtensionesPendientesRecepcion());
        return "recepcion/reservas-pendientes";
    }

    @PostMapping("/check-in")
    public Object validarCheckIn(@RequestParam String tokenQr,
                                 RedirectAttributes redirectAttributes,
                                 HttpServletRequest request) {
        try {
            var reserva = reservaService.registrarCheckIn(tokenQr);
            String mensaje = "Check-in validado para la reserva #" + reserva.getId() + ".";
            if (esAjax(request)) {
                return ResponseEntity.ok(exito(mensaje));
            }
            redirectAttributes.addFlashAttribute("mensaje", mensaje);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            if (esAjax(request)) {
                return ResponseEntity.badRequest().body(error(exception.getMessage()));
            }
            redirectAttributes.addFlashAttribute("errorReserva", exception.getMessage());
        }
        return "redirect:/recepcion/reservas";
    }

    @PostMapping("/{id}/confirmar")
    public Object confirmarPago(@PathVariable Long id,
                                RedirectAttributes redirectAttributes,
                                HttpServletRequest request) {
        try {
            reservaService.actualizarEstadoPendiente(id, EstadoReserva.CONFIRMADA);
            String mensaje = "Pago validado y reserva confirmada.";
            if (esAjax(request)) {
                return ResponseEntity.ok(exito(mensaje));
            }
            redirectAttributes.addFlashAttribute("mensaje", mensaje);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            if (esAjax(request)) {
                return ResponseEntity.badRequest().body(error(ex.getMessage()));
            }
            redirectAttributes.addFlashAttribute("errorReserva", ex.getMessage());
        }
        return "redirect:/recepcion/reservas";
    }

    @PostMapping("/{id}/cancelar")
    public Object cancelar(@PathVariable Long id,
                           RedirectAttributes redirectAttributes,
                           HttpServletRequest request) {
        try {
            reservaService.actualizarEstadoPendiente(id, EstadoReserva.CANCELADA);
            String mensaje = "Solicitud de reserva cancelada.";
            if (esAjax(request)) {
                return ResponseEntity.ok(exito(mensaje));
            }
            redirectAttributes.addFlashAttribute("mensaje", mensaje);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            if (esAjax(request)) {
                return ResponseEntity.badRequest().body(error(ex.getMessage()));
            }
            redirectAttributes.addFlashAttribute("errorReserva", ex.getMessage());
        }
        return "redirect:/recepcion/reservas";
    }

    @PostMapping("/{reservaId}/extensiones/{extensionId}/confirmar")
    public Object confirmarExtension(@PathVariable Long reservaId,
                                     @PathVariable Long extensionId,
                                     RedirectAttributes redirectAttributes,
                                     HttpServletRequest request) {
        try {
            reservaService.actualizarEstadoExtensionRecepcion(
                    reservaId, extensionId, EstadoExtensionReserva.CONFIRMADA);
            String mensaje = "Pago validado y ampliación aplicada a la reserva #" + reservaId + ".";
            if (esAjax(request)) {
                return ResponseEntity.ok(exito(mensaje));
            }
            redirectAttributes.addFlashAttribute("mensaje", mensaje);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            if (esAjax(request)) {
                return ResponseEntity.badRequest().body(error(ex.getMessage()));
            }
            redirectAttributes.addFlashAttribute("errorReserva", ex.getMessage());
        }
        return "redirect:/recepcion/reservas";
    }

    @PostMapping("/{reservaId}/extensiones/{extensionId}/cancelar")
    public Object cancelarExtension(@PathVariable Long reservaId,
                                    @PathVariable Long extensionId,
                                    RedirectAttributes redirectAttributes,
                                    HttpServletRequest request) {
        try {
            reservaService.actualizarEstadoExtensionRecepcion(
                    reservaId, extensionId, EstadoExtensionReserva.CANCELADA);
            String mensaje = "Solicitud de ampliación cancelada para la reserva #" + reservaId + ".";
            if (esAjax(request)) {
                return ResponseEntity.ok(exito(mensaje));
            }
            redirectAttributes.addFlashAttribute("mensaje", mensaje);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            if (esAjax(request)) {
                return ResponseEntity.badRequest().body(error(ex.getMessage()));
            }
            redirectAttributes.addFlashAttribute("errorReserva", ex.getMessage());
        }
        return "redirect:/recepcion/reservas";
    }

    private static boolean esAjax(HttpServletRequest request) {
        String accept = request.getHeader("Accept");
        String requestedWith = request.getHeader("X-Requested-With");
        return (accept != null && accept.contains(MediaType.APPLICATION_JSON_VALUE))
                || "XMLHttpRequest".equalsIgnoreCase(requestedWith);
    }

    private static Map<String, Object> exito(String mensaje) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("ok", true);
        cuerpo.put("mensaje", mensaje);
        return cuerpo;
    }

    private static Map<String, Object> error(String mensaje) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("ok", false);
        cuerpo.put("mensaje", mensaje == null ? "No se pudo completar la operación." : mensaje);
        return cuerpo;
    }
}
