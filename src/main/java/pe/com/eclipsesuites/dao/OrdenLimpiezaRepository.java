package pe.com.eclipsesuites.dao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.com.eclipsesuites.entity.EstadoOrdenLimpieza;
import pe.com.eclipsesuites.entity.OrdenLimpieza;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OrdenLimpiezaRepository extends JpaRepository<OrdenLimpieza, Long> {

    /** Órdenes en los estados dados, más antiguas primero. */
    @Query("""
            select o from OrdenLimpieza o
            join fetch o.habitacion h
            where o.estado in :estados
            order by o.fechaCreacion asc, o.id asc
            """)
    List<OrdenLimpieza> buscarPorEstadosConHabitacion(
            @Param("estados") Collection<EstadoOrdenLimpieza> estados);

    /** Órdenes finalizadas hoy, para el panel de turnaround. */
    @Query("""
            select o from OrdenLimpieza o
            join fetch o.habitacion h
            where o.estado = :estado
              and o.fechaFinalizacion >= :desde and o.fechaFinalizacion < :hasta
            order by o.fechaFinalizacion desc, o.id asc
            """)
    List<OrdenLimpieza> buscarFinalizadasEntre(@Param("estado") EstadoOrdenLimpieza estado,
                                               @Param("desde") java.time.LocalDateTime desde,
                                               @Param("hasta") java.time.LocalDateTime hasta);

    long countByEstado(EstadoOrdenLimpieza estado);

    long countByEstadoIn(Collection<EstadoOrdenLimpieza> estados);

    /** Orden abierta de una habitación (pendiente o en curso). */
    Optional<OrdenLimpieza> findFirstByHabitacionIdAndEstadoIn(
            Integer habitacionId, Collection<EstadoOrdenLimpieza> estados);

    /** Orden abierta generada por una reserva concreta. */
    Optional<OrdenLimpieza> findFirstByReservaIdAndEstadoIn(
            Long reservaId, Collection<EstadoOrdenLimpieza> estados);
}
