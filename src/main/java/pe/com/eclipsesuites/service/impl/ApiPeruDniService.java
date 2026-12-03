package pe.com.eclipsesuites.service.impl;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import pe.com.eclipsesuites.dto.response.ConsultaDniResponseDTO;

import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class ApiPeruDniService {

    private static final String URL_BASE = "https://api.apiperu.pe";
    private static final Pattern NOMBRE_VALIDO =
            Pattern.compile("^[A-Za-zÁÉÍÓÚáéíóúÑñ\\s]{2,100}$");

    private final RestClient restClient;
    private final String apiKey;

    @Autowired
    public ApiPeruDniService(@Value("${app.dni.api-peru.api-key:}") String apiKey) {
        this(RestClient.builder().baseUrl(URL_BASE).build(), apiKey);
    }

    ApiPeruDniService(RestClient restClient, String apiKey) {
        this.restClient = restClient;
        this.apiKey = apiKey;
    }

    public boolean estaConfigurado() {
        return apiKey != null && !apiKey.isBlank();
    }

    public ConsultaDniResponseDTO consultar(String numeroDni) {
        if (!estaConfigurado()) {
            throw new ConsultaDniException(HttpStatus.SERVICE_UNAVAILABLE,
                    "La consulta de DNI no está configurada. Puedes completar tus datos manualmente.");
        }

        RespuestaApiPeru respuesta;
        try {
            respuesta = restClient.post()
                    .uri("/dni")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .body(Map.of("dni", numeroDni))
                    .retrieve()
                    .body(RespuestaApiPeru.class);
        } catch (RestClientException ex) {
            throw new ConsultaDniException(HttpStatus.BAD_GATEWAY,
                    "API Perú no pudo completar la consulta. Inténtalo más tarde o ingresa tus datos manualmente.");
        }

        if (respuesta == null || !respuesta.success() || respuesta.data() == null) {
            throw new ConsultaDniException(HttpStatus.BAD_GATEWAY,
                    "API Perú no pudo confirmar el DNI. Inténtalo más tarde o ingresa tus datos manualmente.");
        }

        String nombre = normalizar(respuesta.data().nombres());
        String apellido = Stream.of(respuesta.data().apellidoPaterno(),
                        respuesta.data().apellidoMaterno())
                .filter(valor -> valor != null && !valor.isBlank())
                .map(this::normalizar)
                .collect(Collectors.joining(" "));

        if (!esNombreValido(nombre) || !esNombreValido(apellido)) {
            throw new ConsultaDniException(HttpStatus.BAD_GATEWAY,
                    "API Perú devolvió datos incompletos. Puedes ingresar tus nombres y apellidos manualmente.");
        }

        return new ConsultaDniResponseDTO(nombre, apellido);
    }

    private String normalizar(String valor) {
        return valor == null ? "" : valor.trim().replaceAll("\\s+", " ");
    }

    private boolean esNombreValido(String valor) {
        return NOMBRE_VALIDO.matcher(valor).matches();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RespuestaApiPeru(boolean success, DatosDni data) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record DatosDni(
            String nombres,
            @JsonProperty("apellido_paterno") String apellidoPaterno,
            @JsonProperty("apellido_materno") String apellidoMaterno
    ) {
    }
}
