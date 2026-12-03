package pe.com.eclipsesuites.dao;
import pe.com.eclipsesuites.entity.AgendaNotificacion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface AgendaNotificacionRepository extends JpaRepository<AgendaNotificacion,Long> {
 List<AgendaNotificacion> findTop100ByDestinatarioInOrderByFechaDesc(List<String> destinatarios);
 List<AgendaNotificacion> findTop20ByDestinatarioOrderByFechaDesc(String destinatario);
 Optional<AgendaNotificacion> findFirstByEventoIdAndDestinatarioAndTitulo(
         Long eventoId, String destinatario, String titulo);
}
