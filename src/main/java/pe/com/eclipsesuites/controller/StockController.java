package pe.com.eclipsesuites.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.com.eclipsesuites.dto.request.ActualizarStockRequestDTO;
import pe.com.eclipsesuites.dto.response.ProductoStockDTO;
import pe.com.eclipsesuites.service.IStockService;

import java.util.List;

/**
 * API de stock de room service para el panel de comandas: consulta y ajuste
 * manual de existencias de la carta.
 */
@RestController
@RequestMapping("/empleado/api/roomservice/stock")
@RequiredArgsConstructor
public class StockController {

    private final IStockService stockService;

    @GetMapping
    public ResponseEntity<List<ProductoStockDTO>> listar() {
        return ResponseEntity.ok(stockService.listarStock());
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ProductoStockDTO> actualizar(@PathVariable Integer id,
                                                       @Valid @RequestBody
                                                       ActualizarStockRequestDTO request) {
        return ResponseEntity.ok(stockService.actualizarStock(
                id, request.getStockDisponible()));
    }
}
