package pe.com.eclipsesuites.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.com.eclipsesuites.dto.request.ConsultaDniRequestDTO;
import pe.com.eclipsesuites.dto.response.ConsultaDniResponseDTO;
import pe.com.eclipsesuites.service.impl.ApiPeruDniService;
import pe.com.eclipsesuites.service.impl.ConsultaDniException;
import pe.com.eclipsesuites.service.impl.ConsultaDniRateLimiter;

import java.util.Map;

@RestController
@RequestMapping("/api/auth/client/dni")
@RequiredArgsConstructor
public class ConsultaDniController {

    private final ApiPeruDniService apiPeruDniService;
    private final ConsultaDniRateLimiter consultaDniRateLimiter;

    @PostMapping("/lookup")
    public ResponseEntity<?> consultar(@Valid @RequestBody ConsultaDniRequestDTO request,
                                       HttpServletRequest httpRequest) {
        if (!apiPeruDniService.estaConfigurado()) {
            return error(HttpStatus.SERVICE_UNAVAILABLE,
                    "La consulta de DNI no está configurada. Puedes completar tus datos manualmente.");
        }
        if (!consultaDniRateLimiter.permitir(httpRequest.getRemoteAddr())) {
            return error(HttpStatus.TOO_MANY_REQUESTS,
                    "Alcanzaste el límite de consultas disponibles. Completa tus datos manualmente o inténtalo más tarde.");
        }

        try {
            ConsultaDniResponseDTO respuesta =
                    apiPeruDniService.consultar(request.numeroDocumento());
            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .body(respuesta);
        } catch (ConsultaDniException ex) {
            return error(ex.getEstado(), ex.getMessage());
        }
    }

    private ResponseEntity<Map<String, String>> error(HttpStatus estado, String mensaje) {
        return ResponseEntity.status(estado)
                .cacheControl(CacheControl.noStore())
                .body(Map.of("mensaje", mensaje));
    }
}
