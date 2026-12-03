package pe.com.eclipsesuites.dao;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import pe.com.eclipsesuites.entity.EstadoAveria;
import pe.com.eclipsesuites.entity.ReporteAveria;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReporteAveriaRepository extends JpaRepository<ReporteAveria, Long> {

    /** Incidencias más recientes con su habitación ya cargada. */
    @EntityGraph(attributePaths = "habitacion")
    List<ReporteAveria> findAllByOrderByFechaCreacionDesc();

    /** Averías más recientes para el feed del empleado, con la suite cargada. */
    @EntityGraph(attributePaths = "habitacion")
    @Query("select a from ReporteAveria a order by a.fechaCreacion desc")
    List<ReporteAveria> buscarRecientes(Pageable pageable);

    /** Primera avería abierta de una habitación. */
    Optional<ReporteAveria> findFirstByHabitacionIdAndEstadoIn(
            Integer habitacionId, Collection<EstadoAveria> estados);

    long countByEstadoIn(Collection<EstadoAveria> estados);
}
