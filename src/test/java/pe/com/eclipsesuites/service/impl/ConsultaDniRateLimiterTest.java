package pe.com.eclipsesuites.service.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsultaDniRateLimiterTest {

    @Test
    void aplicaElLimiteMensualGlobalDeLaInstancia() {
        ConsultaDniRateLimiter rateLimiter = new ConsultaDniRateLimiter(1);

        assertTrue(rateLimiter.permitir("192.0.2.1"));
        assertFalse(rateLimiter.permitir("192.0.2.2"));
    }

    @Test
    void aplicaElLimitePorIpDuranteUnaHora() {
        ConsultaDniRateLimiter rateLimiter = new ConsultaDniRateLimiter(10);

        for (int intento = 0; intento < 5; intento++) {
            assertTrue(rateLimiter.permitir("192.0.2.1"));
        }
        assertFalse(rateLimiter.permitir("192.0.2.1"));
    }
}
