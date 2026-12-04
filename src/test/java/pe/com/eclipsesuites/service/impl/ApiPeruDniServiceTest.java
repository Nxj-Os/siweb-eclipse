package pe.com.eclipsesuites.service.impl;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import pe.com.eclipsesuites.dto.response.ConsultaDniResponseDTO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ApiPeruDniServiceTest {

    @Test
    void consultarEnviaSoloElDniYReduceLaRespuestaAIdentidadBasica() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.apiperu.pe");
        MockRestServiceServer servidor = MockRestServiceServer.bindTo(builder).build();
        ApiPeruDniService servicio = new ApiPeruDniService(builder.build(), "clave-de-prueba");

        servidor.expect(requestTo("https://api.apiperu.pe/dni"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer clave-de-prueba"))
                .andExpect(content().json("{\"dni\":\"12345678\"}"))
                .andRespond(withSuccess("""
                        {"success":true,"message":"exito","data":{
                          "numero":"12345678","nombres":" ANA   MARÍA ",
                          "apellido_paterno":"ROJAS","apellido_materno":"PÉREZ",
                          "direccion":"dato no solicitado"}
                        }
                        """, MediaType.APPLICATION_JSON));

        ConsultaDniResponseDTO respuesta = servicio.consultar("12345678");

        assertEquals(new ConsultaDniResponseDTO("ANA MARÍA", "ROJAS PÉREZ"), respuesta);
        servidor.verify();
    }

    @Test
    void consultarSinClaveNoRealizaSolicitudes() {
        ApiPeruDniService servicio = new ApiPeruDniService(RestClient.builder().build(), "");

        ConsultaDniException error = assertThrows(ConsultaDniException.class,
                () -> servicio.consultar("12345678"));

        assertEquals(503, error.getEstado().value());
    }
}
