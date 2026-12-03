package pe.com.eclipsesuites.service;

import pe.com.eclipsesuites.dto.response.OrdenLimpiezaResponseDTO;

import java.util.List;

/**
 * Órdenes de limpieza generadas por el check-out. Ciclo:
 * {@code PENDIENTE} → {@code EN_CURSO} → {@code FINALIZADA} (la suite
 * vuelve a {@code LIBRE} del rack).
 */
public interface ILimpiezaService {

    /** Órdenes pendientes y en curso, más antiguas primero. */
    List<OrdenLimpiezaResponseDTO> listarOrdenesActivas();

    /** Órdenes finalizadas durante el día de hoy. */
    List<OrdenLimpiezaResponseDTO> listarFinalizadasHoy();

    /** Pasa una orden pendiente a en curso. */
    OrdenLimpiezaResponseDTO iniciarOrden(Long ordenId);

    /** Termina una orden en curso y devuelve la suite al rack como libre. */
    OrdenLimpiezaResponseDTO finalizarOrden(Long ordenId);
}
