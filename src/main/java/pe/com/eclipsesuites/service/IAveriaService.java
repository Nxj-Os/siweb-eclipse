package pe.com.eclipsesuites.service;

import pe.com.eclipsesuites.dto.request.AveriaRequestDTO;
import pe.com.eclipsesuites.dto.response.AveriaResponseDTO;

import java.util.List;

public interface IAveriaService {

    List<AveriaResponseDTO> listarTodas();

    AveriaResponseDTO crear(AveriaRequestDTO request, String usuario);

    AveriaResponseDTO atender(Long id);

    AveriaResponseDTO resolver(Long id);
}
