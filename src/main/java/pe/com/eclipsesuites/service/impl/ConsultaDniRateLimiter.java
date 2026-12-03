package pe.com.eclipsesuites.service.impl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;

@Component
public class ConsultaDniRateLimiter {

    private static final int MAXIMO_POR_IP_Y_HORA = 5;
    private static final int MAXIMO_DIRECCIONES = 10_000;
    private static final Duration DURACION_VENTANA_IP = Duration.ofHours(1);

    private final int limiteMensual;
    private final Map<String, VentanaIp> ventanasIp = new HashMap<>();
    private YearMonth mesActual = YearMonth.now(ZoneOffset.UTC);
    private int consultasDelMes;

    public ConsultaDniRateLimiter(
            @Value("${app.dni.api-peru.limite-mensual:90}") int limiteMensual) {
        this.limiteMensual = limiteMensual;
    }

    public synchronized boolean permitir(String direccionIp) {
        if (direccionIp == null || direccionIp.isBlank()) {
            return false;
        }

        YearMonth mes = YearMonth.now(ZoneOffset.UTC);
        if (!mes.equals(mesActual)) {
            mesActual = mes;
            consultasDelMes = 0;
            ventanasIp.clear();
        }
        if (consultasDelMes >= limiteMensual) {
            return false;
        }

        Instant ahora = Instant.now();
        ventanasIp.entrySet().removeIf(entry ->
                entry.getValue().inicio().plus(DURACION_VENTANA_IP).isBefore(ahora));
        VentanaIp ventana = ventanasIp.get(direccionIp);
        if (ventana == null && ventanasIp.size() >= MAXIMO_DIRECCIONES) {
            return false;
        }
        if (ventana != null && ventana.solicitudes() >= MAXIMO_POR_IP_Y_HORA) {
            return false;
        }

        ventanasIp.put(direccionIp, ventana == null
                ? new VentanaIp(ahora, 1)
                : new VentanaIp(ventana.inicio(), ventana.solicitudes() + 1));
        consultasDelMes++;
        return true;
    }

    private record VentanaIp(Instant inicio, int solicitudes) {
    }
}
