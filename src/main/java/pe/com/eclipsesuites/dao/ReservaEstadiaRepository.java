package pe.com.eclipsesuites.dao;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.com.eclipsesuites.entity.EstadoReserva;
import pe.com.eclipsesuites.entity.ReservaEstadia;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReservaEstadiaRepository extends JpaRepository<ReservaEstadia, Long> {

    List<ReservaEstadia> findByClienteCorreoElectronicoIgnoreCaseOrderByFechaCreacionDesc(
            String correoElectronico);

    Optional<ReservaEstadia> findByIdAndClienteCorreoElectronicoIgnoreCase(
            Long id, String correoElectronico);

    Optional<ReservaEstadia> findByTokenQr(String tokenQr);

    List<ReservaEstadia> findByEstadoReservaOrderByFechaCreacionAsc(EstadoReserva estadoReserva);

    long countByTipoHabitacionIdAndEstadoReservaAndFechaInicioBeforeAndFechaFinAfter(
            Integer idTipoHabitacion, EstadoReserva estadoReserva,
            LocalDateTime fechaFin, LocalDateTime fechaInicio);

    long countByEstadoReserva(EstadoReserva estadoReserva);

    /**
     * Últimas reservas para el tablero del empleado, con cliente, tipo y suite
     * ya resueltos (todas las relaciones son {@code LAZY}).
     */
    @Query("""
            select r from ReservaEstadia r
            join fetch r.cliente
            join fetch r.tipoHabitacion
            left join fetch r.habitacion
            order by r.fechaCreacion desc
            """)
    List<ReservaEstadia> buscarRecientesConCliente(Pageable pageable);

    @Query("""
            select r from ReservaEstadia r
            join fetch r.cliente
            join fetch r.tipoHabitacion
            left join fetch r.habitacion
            where r.estadoReserva = :estadoReserva
            order by coalesce(r.fechaCheckOut, r.fechaCreacion) desc
            """)
    List<ReservaEstadia> buscarRecientesConClientePorEstado(
            @Param("estadoReserva") EstadoReserva estadoReserva, Pageable pageable);

    @Query("""
            select count(r) > 0 from ReservaEstadia r
            where r.habitacion.id = :habitacionId
              and r.fechaInicio < :fin and r.fechaFin > :inicio
              and (r.estadoReserva in :estadosActivos
                   or (r.estadoReserva = :estadoPendiente
                       and r.reservaTemporalHasta > :ahora))
            """)
    boolean existeCruceActivo(@Param("habitacionId") Integer habitacionId,
                              @Param("inicio") LocalDateTime inicio,
                              @Param("fin") LocalDateTime fin,
                              @Param("estadosActivos") List<EstadoReserva> estadosActivos,
                              @Param("estadoPendiente") EstadoReserva estadoPendiente,
                              @Param("ahora") OffsetDateTime ahora);

    @Modifying
    @Query("""
            update ReservaEstadia r
            set r.estadoReserva = :estadoExpirado
            where r.estadoReserva = :estadoPendiente
              and r.reservaTemporalHasta <= :ahora
            """)
    int expirarReservasPendientes(@Param("estadoPendiente") EstadoReserva estadoPendiente,
                                  @Param("estadoExpirado") EstadoReserva estadoExpirado,
                                  @Param("ahora") OffsetDateTime ahora);

    /**
     * Reservas con suite asignada que se solapan con el rango [inicio, fin),
     * con cliente y suite ya resueltos. Alimenta el calendario de ocupación
     * del rack del empleado.
     */
    @Query("""
            select r from ReservaEstadia r
            join fetch r.habitacion h
            join fetch r.cliente c
            where r.estadoReserva in :estados
              and r.habitacion is not null
              and r.fechaInicio is not null
              and r.fechaFin is not null
              and r.fechaInicio < :fin and r.fechaFin > :inicio
            order by h.numHabitacion asc, r.fechaInicio asc
            """)
    List<ReservaEstadia> buscarSolapadasEntre(@Param("estados") Collection<EstadoReserva> estados,
                                              @Param("inicio") LocalDateTime inicio,
                                              @Param("fin") LocalDateTime fin);

    @Query("""
            select r from ReservaEstadia r
            join fetch r.cliente c
            where r.habitacion.id = :habitacionId
              and r.estadoReserva in :estados
              and r.fechaInicio < :fin and r.fechaFin > :inicio
            order by r.fechaInicio asc
            """)
    List<ReservaEstadia> buscarOcupacionDeHabitacion(
            @Param("habitacionId") Integer habitacionId,
            @Param("estados") Collection<EstadoReserva> estados,
            @Param("inicio") LocalDateTime inicio,
            @Param("fin") LocalDateTime fin);

    @Query("""
            select r from ReservaEstadia r
            where r.habitacion.id = :habitacionId
              and r.fechaInicio < :fin and r.fechaFin > :inicio
              and (r.estadoReserva in :estadosActivos
                   or (r.estadoReserva = :estadoPendiente
                       and r.reservaTemporalHasta > :ahora))
            order by r.fechaInicio asc
            """)
    List<ReservaEstadia> buscarOcupacionClientePorHabitacion(
            @Param("habitacionId") Integer habitacionId,
            @Param("estadosActivos") Collection<EstadoReserva> estadosActivos,
            @Param("estadoPendiente") EstadoReserva estadoPendiente,
            @Param("inicio") LocalDateTime inicio,
            @Param("fin") LocalDateTime fin,
            @Param("ahora") OffsetDateTime ahora);

    /**
     * Estadías en curso listas para check-out (salidas del panel de
     * recepción), con cliente, tipo y suite ya resueltos.
     */
    @Query("""
            select r from ReservaEstadia r
            join fetch r.cliente c
            join fetch r.tipoHabitacion t
            left join fetch r.habitacion h
            where r.estadoReserva = :estado
            order by r.fechaFin asc, r.id asc
            """)
    List<ReservaEstadia> buscarPorEstadoConDetalle(@Param("estado") EstadoReserva estado);

    /**
     * Estadías en curso cuya fecha fin ya pasó: es la cola del check-out
     * automático. Se trae la suite resuelta porque el alta de la orden de
     * limpieza la necesita dentro de la misma transacción.
     */
    @Query("""
            select r from ReservaEstadia r
            join fetch r.habitacion h
            join fetch r.cliente c
            where r.estadoReserva = :estado
              and r.fechaFin <= :ahora
            order by r.fechaFin asc, r.id asc
            """)
    List<ReservaEstadia> buscarEnCursoVencidas(@Param("estado") EstadoReserva estado,
                                               @Param("ahora") LocalDateTime ahora);
}