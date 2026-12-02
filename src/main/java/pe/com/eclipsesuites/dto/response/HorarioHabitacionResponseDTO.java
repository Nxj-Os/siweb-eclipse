package pe.com.eclipsesuites.dto.response;

import java.time.LocalDate;
import java.util.List;

public record HorarioHabitacionResponseDTO(
        Integer habitacionId,
        String numero,
        LocalDate fecha,
        List<FranjaHoraria> horas) {

    public record FranjaHoraria(int hora, String estado) {
    }
}
