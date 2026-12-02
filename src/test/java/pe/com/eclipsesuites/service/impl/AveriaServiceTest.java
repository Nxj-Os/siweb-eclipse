package pe.com.eclipsesuites.service.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.com.eclipsesuites.dao.HabitacionRepository;
import pe.com.eclipsesuites.dao.OrdenLimpiezaRepository;
import pe.com.eclipsesuites.dao.ReporteAveriaRepository;
import pe.com.eclipsesuites.dto.request.AveriaRequestDTO;
import pe.com.eclipsesuites.dto.response.AveriaResponseDTO;
import pe.com.eclipsesuites.entity.EstadoAveria;
import pe.com.eclipsesuites.entity.EstadoOrdenLimpieza;
import pe.com.eclipsesuites.entity.Habitacion;
import pe.com.eclipsesuites.entity.OrdenLimpieza;
import pe.com.eclipsesuites.entity.ReporteAveria;
import pe.com.eclipsesuites.entity.TipoAveria;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AveriaServiceTest {

    @Mock
    private ReporteAveriaRepository reporteAveriaRepository;

    @Mock
    private HabitacionRepository habitacionRepository;

    @Mock
    private OrdenLimpiezaRepository ordenLimpiezaRepository;

    @InjectMocks
    private AveriaServiceImpl averiaService;

    private Habitacion habitacion(String estado) {
        return Habitacion.builder()
                .id(27)
                .numHabitacion("401")
                .estadoRack(estado)
                .build();
    }

    private ReporteAveria reporte(Habitacion habitacion, EstadoAveria estado) {
        return ReporteAveria.builder()
                .id(9L)
                .habitacion(habitacion)
                .tipo(TipoAveria.AGUA)
                .descripcion("Fuga en el baño")
                .estado(estado)
                .reportadoPor("recepcion1")
                .fechaCreacion(LocalDateTime.now().minusMinutes(5))
                .build();
    }

    private AveriaRequestDTO request(Integer habitacionId) {
        AveriaRequestDTO request = new AveriaRequestDTO();
        request.setHabitacionId(habitacionId);
        request.setTipo(TipoAveria.AGUA);
        request.setDescripcion("  Fuga en el baño  ");
        return request;
    }

    @Test
    void crearAveriaEnSuiteLibreLaMarcaAveria() {
        Habitacion habitacion = habitacion("LIBRE");
        when(habitacionRepository.findById(27)).thenReturn(Optional.of(habitacion));
        when(reporteAveriaRepository.save(any(ReporteAveria.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        AveriaResponseDTO vista = averiaService.crear(request(27), "recepcion1");

        assertEquals("AVERIA", habitacion.getEstadoRack());
        assertEquals("PENDIENTE", vista.getEstado());
        assertEquals("Fuga en el baño", vista.getDescripcion());
        assertEquals("401", vista.getSuite());
        assertEquals("recepcion1", vista.getReportadoPor());

        ArgumentCaptor<ReporteAveria> captor = ArgumentCaptor.forClass(ReporteAveria.class);
        verify(reporteAveriaRepository).save(captor.capture());
        assertEquals(TipoAveria.AGUA, captor.getValue().getTipo());
        assertNotNull(captor.getValue().getFechaCreacion());
        verify(habitacionRepository).save(habitacion);
    }

    @Test
    void crearEnSuiteOcupadaNoCambiaElRack() {
        Habitacion habitacion = habitacion("OCUPADA");
        when(habitacionRepository.findById(27)).thenReturn(Optional.of(habitacion));
        when(reporteAveriaRepository.save(any(ReporteAveria.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        averiaService.crear(request(27), "recepcion1");

        assertEquals("OCUPADA", habitacion.getEstadoRack());
        verify(habitacionRepository, never()).save(any(Habitacion.class));
    }

    @Test
    void crearAveriaDuranteLimpiezaMantieneElBloqueoPorAveria() {
        Habitacion habitacion = habitacion("LIMPIEZA");
        when(habitacionRepository.findById(27)).thenReturn(Optional.of(habitacion));
        when(reporteAveriaRepository.save(any(ReporteAveria.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        averiaService.crear(request(27), "recepcion1");

        assertEquals("AVERIA", habitacion.getEstadoRack());
        verify(habitacionRepository).save(habitacion);
    }

    @Test
    void atenderPasaDePendienteAEnProceso() {
        ReporteAveria reporte = reporte(habitacion("AVERIA"), EstadoAveria.PENDIENTE);
        when(reporteAveriaRepository.findById(9L)).thenReturn(Optional.of(reporte));
        when(reporteAveriaRepository.save(reporte)).thenReturn(reporte);

        AveriaResponseDTO vista = averiaService.atender(9L);

        assertEquals(EstadoAveria.EN_PROCESO.name(), vista.getEstado());
        assertEquals("En proceso", vista.getEstadoEtiqueta());
    }

    @Test
    void atenderUnaAveriaResueltaLanzaError() {
        ReporteAveria reporte = reporte(habitacion("LIBRE"), EstadoAveria.RESUELTA);
        when(reporteAveriaRepository.findById(9L)).thenReturn(Optional.of(reporte));

        assertThrows(IllegalStateException.class, () -> averiaService.atender(9L));
    }

    @Test
    void resolverLiberaLaSuiteSiNoHayOtrasAbiertas() {
        Habitacion habitacion = habitacion("AVERIA");
        ReporteAveria reporte = reporte(habitacion, EstadoAveria.EN_PROCESO);
        when(reporteAveriaRepository.findById(9L)).thenReturn(Optional.of(reporte));
        when(reporteAveriaRepository.save(reporte)).thenReturn(reporte);
        when(reporteAveriaRepository.findFirstByHabitacionIdAndEstadoIn(
                any(Integer.class), any())).thenReturn(Optional.empty());

        AveriaResponseDTO vista = averiaService.resolver(9L);

        assertEquals(EstadoAveria.RESUELTA.name(), vista.getEstado());
        assertNotNull(reporte.getFechaResolucion());
        assertEquals("LIBRE", habitacion.getEstadoRack());
        verify(habitacionRepository).save(habitacion);
    }

    @Test
    void resolverMantieneBloqueoDeLimpiezaSiQuedaUnaOrdenAbierta() {
        Habitacion habitacion = habitacion("AVERIA");
        ReporteAveria reporte = reporte(habitacion, EstadoAveria.EN_PROCESO);
        when(reporteAveriaRepository.findById(9L)).thenReturn(Optional.of(reporte));
        when(reporteAveriaRepository.save(reporte)).thenReturn(reporte);
        when(reporteAveriaRepository.findFirstByHabitacionIdAndEstadoIn(
                any(Integer.class), any())).thenReturn(Optional.empty());
        when(ordenLimpiezaRepository.findFirstByHabitacionIdAndEstadoIn(
                any(Integer.class), any())).thenReturn(Optional.of(OrdenLimpieza.builder()
                .id(5L).estado(EstadoOrdenLimpieza.EN_CURSO).build()));

        averiaService.resolver(9L);

        assertEquals("LIMPIEZA", habitacion.getEstadoRack());
        verify(habitacionRepository).save(habitacion);
    }

    @Test
    void resolverMantieneAveriaSiOtraSigueAbierta() {
        Habitacion habitacion = habitacion("AVERIA");
        ReporteAveria reporte = reporte(habitacion, EstadoAveria.EN_PROCESO);
        when(reporteAveriaRepository.findById(9L)).thenReturn(Optional.of(reporte));
        when(reporteAveriaRepository.save(reporte)).thenReturn(reporte);
        when(reporteAveriaRepository.findFirstByHabitacionIdAndEstadoIn(
                any(Integer.class), any())).thenReturn(Optional.of(reporte(habitacion,
                EstadoAveria.PENDIENTE)));

        averiaService.resolver(9L);

        assertEquals("AVERIA", habitacion.getEstadoRack());
        verify(habitacionRepository, never()).save(any(Habitacion.class));
    }

    @Test
    void resolverUnaAveriaYaResueltaLanzaError() {
        ReporteAveria reporte = reporte(habitacion("LIBRE"), EstadoAveria.RESUELTA);
        when(reporteAveriaRepository.findById(9L)).thenReturn(Optional.of(reporte));

        assertThrows(IllegalStateException.class, () -> averiaService.resolver(9L));
    }
}
