package pe.com.eclipsesuites.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.com.eclipsesuites.dto.response.CheckoutDetalleResponseDTO;
import pe.com.eclipsesuites.dto.response.CheckoutPendienteResponseDTO;
import pe.com.eclipsesuites.dto.response.CheckoutResultadoResponseDTO;
import pe.com.eclipsesuites.service.IReservaService;

import java.util.List;

/**
 * API del panel de check-out de recepción: lista las estadías en curso y
 * procesa la salida manual (el automático lo corre el job del servicio).
 */
@RestController
@RequestMapping("/empleado/api/checkout")
@RequiredArgsConstructor
public class CheckoutController {

    private final IReservaService reservaService;

    public record ResumenCheckout(int salidas, int vencidas, int enEstadia) {}

    public record RespuestaCheckout(ResumenCheckout resumen,
                                    List<CheckoutPendienteResponseDTO> salidas) {}

    @GetMapping
    public ResponseEntity<RespuestaCheckout> pendientes() {
        List<CheckoutPendienteResponseDTO> salidas = reservaService.listarCheckOutPendientes();
        int vencidas = (int) salidas.stream().filter(CheckoutPendienteResponseDTO::isVencida).count();
        return ResponseEntity.ok(new RespuestaCheckout(
                new ResumenCheckout(salidas.size(), vencidas, salidas.size() - vencidas),
                salidas));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CheckoutDetalleResponseDTO> detalle(@PathVariable Long id) {
        return ResponseEntity.ok(reservaService.obtenerDetalleCheckOut(id));
    }

    @PostMapping("/{id}")
    public ResponseEntity<CheckoutResultadoResponseDTO> procesar(@PathVariable Long id,
                                                                 Authentication authentication) {
        return ResponseEntity.ok(
                reservaService.registrarCheckOut(id, authentication.getName()));
    }
}
