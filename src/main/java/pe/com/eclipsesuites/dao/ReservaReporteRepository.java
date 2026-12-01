package pe.com.eclipsesuites.dao;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import pe.com.eclipsesuites.entity.EstadoReserva;
import pe.com.eclipsesuites.entity.ReservaEstadia;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * Consultas de solo lectura sobre reservas para los reportes. Está separado de
 * {@code ReservaEstadiaRepository} para no tocar el repositorio del módulo de reservas.
 */
public interface ReservaReporteRepository extends Repository<ReservaEstadia, Long> {

    /** Reservas en los estados dados cuyo ingreso cae en [desde, hasta). */
    @Query("""
            select r from ReservaEstadia r
            join fetch r.tipoHabitacion
            left join fetch r.habitacion
            where r.estadoReserva in :estados
              and r.fechaInicio >= :desde and r.fechaInicio < :hasta
            order by r.fechaInicio asc
            """)
    List<ReservaEstadia> findPorIngresoEntre(@Param("estados") Collection<EstadoReserva> estados,
                                             @Param("desde") LocalDateTime desde,
                                             @Param("hasta") LocalDateTime hasta);

    /** Reservas en los estados dados cuyo pago cae en [desde, hasta): base del cierre de caja. */
    @Query("""
            select r from ReservaEstadia r
            join fetch r.tipoHabitacion
            left join fetch r.habitacion
            where r.estadoReserva in :estados
              and r.fechaPago >= :desde and r.fechaPago < :hasta
            order by r.fechaPago asc
            """)
    List<ReservaEstadia> findPorFechaPagoEntre(@Param("estados") Collection<EstadoReserva> estados,
                                               @Param("desde") LocalDateTime desde,
                                               @Param("hasta") LocalDateTime hasta);

    /** Reservas con check-in cuya estadía sigue vigente en el instante dado. */
    @Query("""
            select r from ReservaEstadia r
            join fetch r.habitacion
            where r.estadoReserva = :estado
              and r.fechaInicio <= :ahora and r.fechaFin > :ahora
            """)
    List<ReservaEstadia> findEnCurso(@Param("estado") EstadoReserva estado,
                                     @Param("ahora") LocalDateTime ahora);
}
