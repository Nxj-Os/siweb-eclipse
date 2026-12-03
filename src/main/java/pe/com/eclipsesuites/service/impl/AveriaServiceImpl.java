package pe.com.eclipsesuites.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.com.eclipsesuites.dao.HabitacionRepository;
import pe.com.eclipsesuites.dao.OrdenLimpiezaRepository;
import pe.com.eclipsesuites.dao.ReporteAveriaRepository;
import pe.com.eclipsesuites.dto.request.AveriaRequestDTO;
import pe.com.eclipsesuites.dto.response.AveriaResponseDTO;
import pe.com.eclipsesuites.entity.EstadoAveria;
import pe.com.eclipsesuites.entity.EstadoOrdenLimpieza;
import pe.com.eclipsesuites.entity.Habitacion;
import pe.com.eclipsesuites.entity.ReporteAveria;
import pe.com.eclipsesuites.service.IAveriaService;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AveriaServiceImpl implements IAveriaService {

    private static final List<EstadoAveria> ESTADOS_ABIERTOS =
            List.of(EstadoAveria.PENDIENTE, EstadoAveria.EN_PROCESO);
    private static final List<EstadoOrdenLimpieza> ESTADOS_LIMPIEZA_ABIERTOS =
            List.of(EstadoOrdenLimpieza.PENDIENTE, EstadoOrdenLimpieza.EN_CURSO);

    private final ReporteAveriaRepository reporteAveriaRepository;
    private final HabitacionRepository habitacionRepository;
    private final OrdenLimpiezaRepository ordenLimpiezaRepository;

    @Override
    @Transactional(readOnly = true)
    public List<AveriaResponseDTO> listarTodas() {
        return reporteAveriaRepository.findAllByOrderByFechaCreacionDesc()
                .stream()
                .map(this::vista)
                .toList();
    }

    @Override
    @Transactional
    public AveriaResponseDTO crear(AveriaRequestDTO request, String usuario) {
        Habitacion habitacion = habitacionRepository.findById(request.getHabitacionId())
                .orElseThrow(() -> new IllegalArgumentException("La habitación no existe."));
        LocalDateTime ahora = LocalDateTime.now();
        ReporteAveria reporte = ReporteAveria.builder()
                .habitacion(habitacion)
                .tipo(request.getTipo())
                .descripcion(request.getDescripcion().trim())
                .estado(EstadoAveria.PENDIENTE)
                .reportadoPor(usuario)
                .fechaCreacion(ahora)
                .build();
        if (!"OCUPADA".equalsIgnoreCase(habitacion.getEstadoRack())) {
            habitacion.setEstadoRack("AVERIA");
            habitacionRepository.save(habitacion);
        }
        return vista(reporteAveriaRepository.save(reporte));
    }

    @Override
    @Transactional
    public AveriaResponseDTO atender(Long id) {
        ReporteAveria reporte = buscarReporte(id);
        if (reporte.getEstado() != EstadoAveria.PENDIENTE) {
            throw new IllegalStateException("Solo se puede atender una avería pendiente.");
        }
        reporte.setEstado(EstadoAveria.EN_PROCESO);
        return vista(reporteAveriaRepository.save(reporte));
    }

    @Override
    @Transactional
    public AveriaResponseDTO resolver(Long id) {
        ReporteAveria reporte = buscarReporte(id);
        if (reporte.getEstado() == EstadoAveria.RESUELTA) {
            throw new IllegalStateException("La avería ya está resuelta.");
        }
        reporte.setEstado(EstadoAveria.RESUELTA);
        reporte.setFechaResolucion(LocalDateTime.now());
        Habitacion habitacion = reporte.getHabitacion();
        if (habitacion != null && "AVERIA".equalsIgnoreCase(habitacion.getEstadoRack())
                && !hayOtraAveriaAbierta(habitacion.getId())) {
            boolean limpiezaPendiente = ordenLimpiezaRepository
                    .findFirstByHabitacionIdAndEstadoIn(habitacion.getId(),
                            ESTADOS_LIMPIEZA_ABIERTOS)
                    .isPresent();
            habitacion.setEstadoRack(limpiezaPendiente ? "LIMPIEZA" : "LIBRE");
            habitacionRepository.save(habitacion);
        }
        return vista(reporteAveriaRepository.save(reporte));
    }

    private boolean hayOtraAveriaAbierta(Integer habitacionId) {
        return reporteAveriaRepository
                .findFirstByHabitacionIdAndEstadoIn(habitacionId, ESTADOS_ABIERTOS)
                .isPresent();
    }

    private ReporteAveria buscarReporte(Long id) {
        return reporteAveriaRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("La avería no existe."));
    }

    private AveriaResponseDTO vista(ReporteAveria reporte) {
        return AveriaResponseDTO.builder()
                .id(reporte.getId())
                .suite(reporte.getHabitacion() == null
                        ? "Sin suite" : reporte.getHabitacion().getNumHabitacion())
                .tipo(reporte.getTipo().name())
                .tipoEtiqueta(reporte.getTipo().getEtiqueta())
                .descripcion(reporte.getDescripcion())
                .estado(reporte.getEstado().name())
                .estadoEtiqueta(reporte.getEstado().getEtiqueta())
                .reportadoPor(reporte.getReportadoPor())
                .fechaCreacion(reporte.getFechaCreacion())
                .fechaResolucion(reporte.getFechaResolucion())
                .build();
    }
}
