package pe.com.eclipsesuites.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.com.eclipsesuites.dao.HabitacionRepository;
import pe.com.eclipsesuites.dao.OrdenLimpiezaRepository;
import pe.com.eclipsesuites.dao.ReporteAveriaRepository;
import pe.com.eclipsesuites.dto.response.OrdenLimpiezaResponseDTO;
import pe.com.eclipsesuites.entity.EstadoAveria;
import pe.com.eclipsesuites.entity.EstadoOrdenLimpieza;
import pe.com.eclipsesuites.entity.Habitacion;
import pe.com.eclipsesuites.entity.OrdenLimpieza;
import pe.com.eclipsesuites.service.ILimpiezaService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LimpiezaServiceImpl implements ILimpiezaService {

    private static final List<EstadoOrdenLimpieza> ESTADOS_ABIERTOS =
            List.of(EstadoOrdenLimpieza.PENDIENTE, EstadoOrdenLimpieza.EN_CURSO);
    private static final List<EstadoAveria> ESTADOS_AVERIA_ABIERTOS =
            List.of(EstadoAveria.PENDIENTE, EstadoAveria.EN_PROCESO);

    private final OrdenLimpiezaRepository ordenLimpiezaRepository;
    private final HabitacionRepository habitacionRepository;
    private final ReporteAveriaRepository reporteAveriaRepository;

    @Override
    @Transactional(readOnly = true)
    public List<OrdenLimpiezaResponseDTO> listarOrdenesActivas() {
        return ordenLimpiezaRepository.buscarPorEstadosConHabitacion(ESTADOS_ABIERTOS)
                .stream()
                .map(this::vista)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrdenLimpiezaResponseDTO> listarFinalizadasHoy() {
        LocalDate hoy = LocalDate.now();
        return ordenLimpiezaRepository
                .buscarFinalizadasEntre(EstadoOrdenLimpieza.FINALIZADA,
                        hoy.atStartOfDay(), hoy.plusDays(1).atStartOfDay())
                .stream()
                .map(this::vista)
                .toList();
    }

    @Override
    @Transactional
    public OrdenLimpiezaResponseDTO iniciarOrden(Long ordenId) {
        OrdenLimpieza orden = buscarOrden(ordenId);
        if (orden.getEstado() != EstadoOrdenLimpieza.PENDIENTE) {
            throw new IllegalStateException("Solo se puede iniciar una orden pendiente.");
        }
        orden.setEstado(EstadoOrdenLimpieza.EN_CURSO);
        orden.setFechaInicio(LocalDateTime.now());
        return vista(ordenLimpiezaRepository.save(orden));
    }

    @Override
    @Transactional
    public OrdenLimpiezaResponseDTO finalizarOrden(Long ordenId) {
        OrdenLimpieza orden = buscarOrden(ordenId);
        if (orden.getEstado() != EstadoOrdenLimpieza.EN_CURSO) {
            throw new IllegalStateException("Primero debes iniciar la limpieza.");
        }
        orden.setEstado(EstadoOrdenLimpieza.FINALIZADA);
        orden.setFechaFinalizacion(LocalDateTime.now());
        Habitacion habitacion = orden.getHabitacion();
        if (habitacion != null && "LIMPIEZA".equalsIgnoreCase(habitacion.getEstadoRack())) {
            boolean averiaPendiente = reporteAveriaRepository
                    .findFirstByHabitacionIdAndEstadoIn(habitacion.getId(),
                            ESTADOS_AVERIA_ABIERTOS)
                    .isPresent();
            habitacion.setEstadoRack(averiaPendiente ? "AVERIA" : "LIBRE");
            habitacionRepository.save(habitacion);
        }
        return vista(ordenLimpiezaRepository.save(orden));
    }

    private OrdenLimpieza buscarOrden(Long ordenId) {
        return ordenLimpiezaRepository.findById(ordenId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "La orden de limpieza no existe."));
    }

    private OrdenLimpiezaResponseDTO vista(OrdenLimpieza orden) {
        return OrdenLimpiezaResponseDTO.builder()
                .ordenId(orden.getId())
                .suite(orden.getHabitacion() == null
                        ? "Sin suite" : orden.getHabitacion().getNumHabitacion())
                .estado(orden.getEstado().name())
                .estadoEtiqueta(orden.getEstado().getEtiqueta())
                .fechaCreacion(orden.getFechaCreacion())
                .fechaInicio(orden.getFechaInicio())
                .fechaFinalizacion(orden.getFechaFinalizacion())
                .reservaId(orden.getReserva() == null ? null : orden.getReserva().getId())
                .creadoPor(orden.getCreadoPor())
                .build();
    }
}
