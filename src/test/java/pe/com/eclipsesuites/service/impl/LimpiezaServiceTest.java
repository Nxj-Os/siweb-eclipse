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
import pe.com.eclipsesuites.dto.response.OrdenLimpiezaResponseDTO;
import pe.com.eclipsesuites.entity.EstadoAveria;
import pe.com.eclipsesuites.entity.EstadoOrdenLimpieza;
import pe.com.eclipsesuites.entity.Habitacion;
import pe.com.eclipsesuites.entity.OrdenLimpieza;
import pe.com.eclipsesuites.entity.ReporteAveria;
import pe.com.eclipsesuites.entity.ReservaEstadia;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LimpiezaServiceTest {

    @Mock
    private OrdenLimpiezaRepository ordenLimpiezaRepository;

    @Mock
    private HabitacionRepository habitacionRepository;

    @Mock
    private ReporteAveriaRepository reporteAveriaRepository;

    @InjectMocks
    private LimpiezaServiceImpl limpiezaService;

    private Habitacion suiteEnLimpieza() {
        return Habitacion.builder()
                .id(27)
                .numHabitacion("401")
                .estadoRack("LIMPIEZA")
                .build();
    }

    private OrdenLimpieza ordenPendiente(Habitacion habitacion) {
        return OrdenLimpieza.builder()
                .id(5L)
                .habitacion(habitacion)
                .estado(EstadoOrdenLimpieza.PENDIENTE)
                .fechaCreacion(LocalDateTime.now().minusMinutes(10))
                .creadoPor("recepcion1")
                .build();
    }

    @Test
    void iniciarOrdenPasaDePendienteAEnCurso() {
        OrdenLimpieza orden = ordenPendiente(suiteEnLimpieza());
        when(ordenLimpiezaRepository.findById(5L)).thenReturn(Optional.of(orden));
        when(ordenLimpiezaRepository.save(orden)).thenReturn(orden);

        OrdenLimpiezaResponseDTO vista = limpiezaService.iniciarOrden(5L);

        assertEquals(EstadoOrdenLimpieza.EN_CURSO.name(), vista.getEstado());
        assertEquals("En curso", vista.getEstadoEtiqueta());
        assertNotNull(orden.getFechaInicio());
        assertEquals("401", vista.getSuite());
    }

    @Test
    void finalizarOrdenDevuelveLaSuiteAlRack() {
        Habitacion habitacion = suiteEnLimpieza();
        OrdenLimpieza orden = OrdenLimpieza.builder()
                .id(5L)
                .habitacion(habitacion)
                .reserva(ReservaEstadia.builder().id(11L).build())
                .estado(EstadoOrdenLimpieza.EN_CURSO)
                .fechaCreacion(LocalDateTime.now().minusMinutes(20))
                .fechaInicio(LocalDateTime.now().minusMinutes(5))
                .build();
        when(ordenLimpiezaRepository.findById(5L)).thenReturn(Optional.of(orden));
        when(ordenLimpiezaRepository.save(orden)).thenReturn(orden);

        OrdenLimpiezaResponseDTO vista = limpiezaService.finalizarOrden(5L);

        assertEquals(EstadoOrdenLimpieza.FINALIZADA.name(), vista.getEstado());
        assertNotNull(orden.getFechaFinalizacion());
        assertEquals("LIBRE", habitacion.getEstadoRack());
        assertEquals(11L, vista.getReservaId());
        verify(habitacionRepository).save(habitacion);
    }

    @Test
    void finalizarOrdenMantieneLaSuiteBloqueadaSiHayAveriaAbierta() {
        Habitacion habitacion = suiteEnLimpieza();
        OrdenLimpieza orden = OrdenLimpieza.builder()
                .id(5L)
                .habitacion(habitacion)
                .estado(EstadoOrdenLimpieza.EN_CURSO)
                .fechaCreacion(LocalDateTime.now().minusMinutes(20))
                .fechaInicio(LocalDateTime.now().minusMinutes(5))
                .build();
        when(ordenLimpiezaRepository.findById(5L)).thenReturn(Optional.of(orden));
        when(ordenLimpiezaRepository.save(orden)).thenReturn(orden);
        when(reporteAveriaRepository.findFirstByHabitacionIdAndEstadoIn(
                27, java.util.List.of(EstadoAveria.PENDIENTE, EstadoAveria.EN_PROCESO)))
                .thenReturn(Optional.of(ReporteAveria.builder()
                        .estado(EstadoAveria.EN_PROCESO).build()));

        limpiezaService.finalizarOrden(5L);

        assertEquals("AVERIA", habitacion.getEstadoRack());
        verify(habitacionRepository).save(habitacion);
    }

    @Test
    void finalizarSinIniciarLanzaError() {
        OrdenLimpieza orden = ordenPendiente(suiteEnLimpieza());
        when(ordenLimpiezaRepository.findById(5L)).thenReturn(Optional.of(orden));

        assertThrows(IllegalStateException.class,
                () -> limpiezaService.finalizarOrden(5L));
        verify(habitacionRepository, org.mockito.Mockito.never())
                .save(any(Habitacion.class));
    }

    @Test
    void iniciarOrdenYaEnCursoLanzaError() {
        OrdenLimpieza orden = ordenPendiente(suiteEnLimpieza());
        orden.setEstado(EstadoOrdenLimpieza.EN_CURSO);
        when(ordenLimpiezaRepository.findById(5L)).thenReturn(Optional.of(orden));

        assertThrows(IllegalStateException.class,
                () -> limpiezaService.iniciarOrden(5L));
    }

    @Test
    void ordenInexistenteRetornaError() {
        when(ordenLimpiezaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> limpiezaService.iniciarOrden(99L));
    }

    @Test
    void ordenPendienteSinHabitacionNoRompeElVista() {
        OrdenLimpieza orden = OrdenLimpieza.builder()
                .id(7L)
                .estado(EstadoOrdenLimpieza.PENDIENTE)
                .fechaCreacion(LocalDateTime.now())
                .build();
        when(ordenLimpiezaRepository.findById(7L)).thenReturn(Optional.of(orden));
        when(ordenLimpiezaRepository.save(orden)).thenReturn(orden);

        OrdenLimpiezaResponseDTO vista = limpiezaService.iniciarOrden(7L);

        assertEquals("Sin suite", vista.getSuite());
        assertEquals(EstadoOrdenLimpieza.EN_CURSO.name(), vista.getEstado());
    }
}
