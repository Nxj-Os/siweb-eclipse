package pe.com.eclipsesuites.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.com.eclipsesuites.dto.request.AveriaRequestDTO;
import pe.com.eclipsesuites.dto.response.AveriaResponseDTO;
import pe.com.eclipsesuites.service.IAveriaService;

import java.time.LocalDate;
import java.util.List;

/**
 * API de averías del portal de operaciones: registrar incidencias y llevarlas
 * de {@code PENDIENTE} a {@code EN_PROCESO} y {@code RESUELTA}.
 */
@RestController
@RequestMapping("/empleado/api/averias")
@RequiredArgsConstructor
public class AveriasController {

    private final IAveriaService averiaService;

    public record ResumenAverias(int abiertas, int enProceso, int resueltasHoy) {}

    public record RespuestaAverias(ResumenAverias resumen, List<AveriaResponseDTO> averias) {}

    @GetMapping
    public ResponseEntity<RespuestaAverias> listar() {
        List<AveriaResponseDTO> averias = averiaService.listarTodas();
        int abiertas = (int) averias.stream()
                .filter(averia -> "PENDIENTE".equals(averia.getEstado())).count();
        int enProceso = (int) averias.stream()
                .filter(averia -> "EN_PROCESO".equals(averia.getEstado())).count();
        LocalDate hoy = LocalDate.now();
        int resueltasHoy = (int) averias.stream()
                .filter(averia -> "RESUELTA".equals(averia.getEstado()))
                .filter(averia -> averia.getFechaResolucion() != null)
                .filter(averia -> averia.getFechaResolucion().toLocalDate().equals(hoy))
                .count();
        return ResponseEntity.ok(new RespuestaAverias(
                new ResumenAverias(abiertas, enProceso, resueltasHoy), averias));
    }

    @PostMapping
    public ResponseEntity<AveriaResponseDTO> crear(@Valid @RequestBody AveriaRequestDTO request,
                                                   Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(averiaService.crear(request, authentication.getName()));
    }

    @PostMapping("/{id}/atender")
    public ResponseEntity<AveriaResponseDTO> atender(@PathVariable Long id) {
        return ResponseEntity.ok(averiaService.atender(id));
    }

    @PostMapping("/{id}/resolver")
    public ResponseEntity<AveriaResponseDTO> resolver(@PathVariable Long id) {
        return ResponseEntity.ok(averiaService.resolver(id));
    }
}
