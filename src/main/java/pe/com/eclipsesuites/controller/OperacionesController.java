package pe.com.eclipsesuites.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.com.eclipsesuites.dto.response.OrdenLimpiezaResponseDTO;
import pe.com.eclipsesuites.service.ILimpiezaService;

import java.util.List;

/**
 * API del turnaround de limpieza: resumen del tablero, órdenes abiertas y
 * transiciones {@code PENDIENTE → EN_CURSO → FINALIZADA}.
 */
@RestController
@RequestMapping("/empleado/api/limpieza")
@RequiredArgsConstructor
public class OperacionesController {

    private final ILimpiezaService limpiezaService;

    public record ResumenLimpieza(int pendientes, int enCurso, int finalizadasHoy) {}

    public record RespuestaLimpieza(ResumenLimpieza resumen,
                                    List<OrdenLimpiezaResponseDTO> ordenes) {}

    @GetMapping
    public ResponseEntity<RespuestaLimpieza> tablero() {
        List<OrdenLimpiezaResponseDTO> activas = limpiezaService.listarOrdenesActivas();
        List<OrdenLimpiezaResponseDTO> finalizadas = limpiezaService.listarFinalizadasHoy();
        int pendientes = (int) activas.stream()
                .filter(orden -> "PENDIENTE".equals(orden.getEstado())).count();
        int enCurso = (int) activas.stream()
                .filter(orden -> "EN_CURSO".equals(orden.getEstado())).count();
        return ResponseEntity.ok(new RespuestaLimpieza(
                new ResumenLimpieza(pendientes, enCurso, finalizadas.size()),
                activas));
    }

    @PostMapping("/{id}/iniciar")
    public ResponseEntity<OrdenLimpiezaResponseDTO> iniciar(@PathVariable Long id) {
        return ResponseEntity.ok(limpiezaService.iniciarOrden(id));
    }

    @PostMapping("/{id}/finalizar")
    public ResponseEntity<OrdenLimpiezaResponseDTO> finalizar(@PathVariable Long id) {
        return ResponseEntity.ok(limpiezaService.finalizarOrden(id));
    }
}
