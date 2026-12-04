package pe.com.eclipsesuites.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.com.eclipsesuites.dto.response.CatalogoChatbotResponseDTO;
import pe.com.eclipsesuites.dto.response.HabitacionCardDTO;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Respuestas escritas en el servidor con datos reales de la base. Es el motor
 * del modo público, donde no se invoca Gemini.
 */
@Service
public class RespuestasPredefinidas {

    static final String MENSAJE_SALUDO = """
            Hola, soy el asistente de Eclipse Suites.
            Puedo ayudarte con tarifas, disponibilidad, servicios y políticas de estadía.
            ¿Qué te gustaría saber?""";

    static final String CTA_REGISTRO = """
            Para consultas abiertas necesitas una cuenta de cliente.
            Crea tu cuenta en /registro y podrás hablar con el asistente sin límites.
            Mientras tanto, elige una de las opciones de abajo.""";

    static final String SIN_TARIFAS = "Aún no tenemos tarifas publicadas. Revisa el catálogo "
            + "de suites y vuelve a preguntar más tarde.";

    static final String SIN_DISPONIBILIDAD = "Hoy no tenemos suites libres. Puedes ver todas "
            + "las opciones en el catálogo: [Ver catálogo](/catalogo)";

    static final String FALLBACK_CLIENTE = "No pude preparar una respuesta para esa consulta. "
            + "Puedes reformularla o preguntar por tarifas, disponibilidad o suites.";

    private static final List<String> SERVICIOS = List.of(
            "Recepción y seguridad 24 horas",
            "Desayuno buffet incluido en tarifas seleccionadas",
            "Wi-Fi sin costo en todas las suites",
            "Estacionamiento vigilado",
            "Room service durante el día",
            "Limpieza diaria de suite",
            "Jacuzzi en suites temáticas premium");

    private static final List<String> POLITICAS = List.of(
            "Check-in desde las 14:00 y check-out hasta las 12:00.",
            "Se solicita documento de identidad al llegar.",
            "Menores de edad deben estar acompañados por un adulto.",
            "No se permite fumar dentro de las suites.",
            "Mascotas: consulta antes de reservar.",
            "Cancelaciones: consulta las condiciones para tu fecha.");

    private static final List<String> UBICACION = List.of(
            "Recepción atiende las 24 horas.",
            "Check-in desde las 14:00 y check-out hasta las 12:00.",
            "Consulta el detalle de cada suite en el catálogo.");

    private final ChatContextoBuilder contextoBuilder;

    public RespuestasPredefinidas(ChatContextoBuilder contextoBuilder) {
        this.contextoBuilder = contextoBuilder;
    }

    @Transactional(readOnly = true)
    public String responder(Intencion intencion) {
        return switch (intencion) {
            case SALUDO -> MENSAJE_SALUDO;
            case TARIFA -> textoTarifas();
            case DISPONIBILIDAD -> textoDisponibilidad();
            case SERVICIOS -> "Estos son nuestros servicios:\n" + enumerar(SERVICIOS);
            case UBICACION -> "Sobre tu estadía:\n" + enumerar(UBICACION);
            case POLITICAS -> "Políticas de estadía:\n" + enumerar(POLITICAS);
            case RESERVA -> suitesRecomendadas("Para reservar, elige una suite disponible "
                    + "y continúa desde su ficha:");
            case DERIVAR_RECEPCION -> suitesRecomendadas(
                    "Mientras tanto, te recomiendo estas suites:");
            case DESPEDIDA -> "¡Que tengas una buena estancia! Cuando quieras sigo aquí "
                    + "para ayudarte con tarifas o disponibilidad.";
            case OTRO -> CTA_REGISTRO;
        };
    }

    /**
     * Ofrece las suites libres agrupadas por tipo, cada una con su estado
     * «está libre» y un botón Ver que lleva al detalle de la suite.
     */
    @Transactional(readOnly = true)
    public String suitesRecomendadas(String introduccion) {
        CatalogoChatbotResponseDTO catalogo = contextoBuilder.catalogo();
        List<HabitacionCardDTO> libres = catalogo.habitaciones().stream()
                .filter(HabitacionCardDTO::disponible)
                .toList();
        if (libres.isEmpty()) {
            return SIN_DISPONIBILIDAD;
        }
        return listadoSuitesLibres(libres, introduccion);
    }

    @Transactional(readOnly = true)
    public String textoTarifas() {
        Map<String, BigDecimal> tarifas = contextoBuilder.tarifasPorTipo();
        if (tarifas.isEmpty()) {
            return SIN_TARIFAS;
        }
        String listado = tarifas.entrySet().stream()
                .map(entrada -> "- " + entrada.getKey() + ": desde S/. "
                        + entrada.getValue().setScale(2, RoundingMode.HALF_UP).toPlainString())
                .collect(Collectors.joining("\n"));
        return "Tarifas de referencia por suite:\n" + listado
                + "\n\nEl precio final depende de la modalidad y las fechas. "
                + "Pregunta por la disponibilidad si ya te interesa alguna suite.";
    }

    @Transactional(readOnly = true)
    public String textoDisponibilidad() {
        CatalogoChatbotResponseDTO catalogo = contextoBuilder.catalogo();
        List<HabitacionCardDTO> libres = catalogo.habitaciones().stream()
                .filter(HabitacionCardDTO::disponible)
                .toList();
        if (libres.isEmpty()) {
            return SIN_DISPONIBILIDAD;
        }
        return listadoSuitesLibres(libres,
                "Tenemos " + libres.size() + " de " + catalogo.total()
                        + " suites disponibles ahora mismo:");
    }

    /**
     * Agrupa las suites libres por tipo y agrega a cada línea el botón Ver
     * hacia el detalle de la suite (`/catalogo/{codTipo}`).
     */
    private static String listadoSuitesLibres(List<HabitacionCardDTO> libres,
                                              String introduccion) {
        Map<String, String> nombres = new LinkedHashMap<>();
        Map<String, List<String>> numeros = new LinkedHashMap<>();
        List<HabitacionCardDTO> sinCodigo = new ArrayList<>();
        for (HabitacionCardDTO card : libres) {
            if (card.codTipo() == null || card.codTipo().isBlank()) {
                sinCodigo.add(card);
                continue;
            }
            nombres.putIfAbsent(card.codTipo(),
                    card.nombreTematico() == null ? card.codTipo() : card.nombreTematico());
            numeros.computeIfAbsent(card.codTipo(), clave -> new ArrayList<>())
                    .add(card.numHabitacion());
        }
        StringBuilder texto = new StringBuilder(introduccion).append("\n");
        numeros.forEach((cod, nums) -> {
            String nombre = nombres.get(cod);
            texto.append("- ").append(nombre).append(": ")
                    .append(nums.size())
                    .append(nums.size() == 1 ? " habitación libre" : " habitaciones libres")
                    .append(" — está libre [Ver ").append(nombre)
                    .append("](/catalogo/").append(cod).append(")\n");
        });
        for (HabitacionCardDTO card : sinCodigo) {
            texto.append("- ").append(card.numHabitacion()).append(" (")
                    .append(card.nombreTematico() == null ? "suite" : card.nombreTematico())
                    .append(", piso ").append(card.piso()).append(") — está libre\n");
        }
        if (sinCodigo.size() == libres.size()) {
            texto.append("\n[Ver catálogo](/catalogo)");
        } else {
            texto.append("\nPulsa Ver para ver el detalle de cada suite.");
        }
        return texto.toString();
    }

    /**
     * Respuesta de respaldo para un cliente cuando Gemini no está disponible.
     * Evita mostrarle el mensaje de registro, que solo aplica al modo público.
     */
    @Transactional(readOnly = true)
    public String responderParaCliente(Intencion intencion) {
        if (intencion == Intencion.OTRO) {
            return FALLBACK_CLIENTE;
        }
        return responder(intencion);
    }

    static List<String> sugerenciasDe(Intencion intencion) {
        return switch (intencion) {
            case SALUDO, SERVICIOS, UBICACION, POLITICAS ->
                    List.of("¿Cuánto cuesta una suite?",
                            "¿Qué suites están disponibles?", "¿Cuál es el horario de check-in?");
            case TARIFA, DISPONIBILIDAD ->
                    List.of("¿Qué suites están disponibles?",
                            "¿Qué servicios incluyen?", "¿Cuál es el horario de check-in?");
            default -> ChatContextoBuilder.sugerenciasIniciales();
        };
    }

    private static String enumerar(List<String> elementos) {
        return elementos.stream()
                .map(elemento -> "- " + elemento)
                .collect(Collectors.joining("\n"));
    }
}
