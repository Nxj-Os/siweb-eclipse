package pe.com.eclipsesuites.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.com.eclipsesuites.dto.request.ActualizarEstadoPedidoRequestDTO;
import pe.com.eclipsesuites.dto.request.CrearPedidoRequestDTO;
import pe.com.eclipsesuites.dto.response.CartaResponseDTO;
import pe.com.eclipsesuites.dto.response.PedidoResponseDTO;
import pe.com.eclipsesuites.service.IRoomServiceService;

import java.util.List;

/**
 * API de la carta de room service. Los clientes requieren una estadía
 * con check-in vigente; el acceso por QR se limita a ese token. El PATCH
 * de estado exige empleado autenticado (ROOMSERVICE o ADMIN).
 */
@RestController
@RequestMapping("/api/roomservice")
@RequiredArgsConstructor
public class RoomServiceController {

    private final IRoomServiceService roomServiceService;

    @GetMapping("/menu")
    public CartaResponseDTO obtenerCarta(@RequestParam(required = false) String token,
                                         @RequestParam(required = false) String q,
                                         @RequestParam(required = false) Integer idCategoria,
                                         Authentication authentication) {
        return roomServiceService.obtenerCarta(token, q, idCategoria,
                correoCliente(authentication));
    }

    @GetMapping("/acceso")
    public ResponseEntity<Void> validarAcceso(
            @RequestParam(required = false) String token, Authentication authentication) {
        roomServiceService.validarAcceso(token, correoCliente(authentication));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/pedidos")
    public ResponseEntity<PedidoResponseDTO> crearPedido(
            @Valid @RequestBody CrearPedidoRequestDTO request,
            Authentication authentication) {
        PedidoResponseDTO pedido = roomServiceService.crearPedido(request,
                correoCliente(authentication));
        return ResponseEntity.status(HttpStatus.CREATED).body(pedido);
    }

    private String correoCliente(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        boolean esCliente = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_CLIENTE".equals(authority.getAuthority()));
        return esCliente ? authentication.getName() : null;
    }

    @GetMapping("/pedidos")
    public List<PedidoResponseDTO> listarPedidos() {
        return roomServiceService.listarPedidos();
    }

    @GetMapping("/pedidos/{codigo}")
    public PedidoResponseDTO obtenerPedido(@PathVariable String codigo,
                                           @RequestParam(required = false) String token) {
        return roomServiceService.obtenerPedido(token, codigo);
    }

    @PatchMapping("/pedidos/{codigo}/estado")
    public PedidoResponseDTO actualizarEstado(
            @PathVariable String codigo,
            @Valid @RequestBody ActualizarEstadoPedidoRequestDTO request) {
        return roomServiceService.actualizarEstadoPedido(codigo, request.getEstado());
    }
}
