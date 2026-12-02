package pe.com.eclipsesuites.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pe.com.eclipsesuites.dao.HabitacionRepository;
import pe.com.eclipsesuites.dao.ModalidadTurnoRepository;
import pe.com.eclipsesuites.dao.TarifaHabitacionRepository;
import pe.com.eclipsesuites.dao.TipoHabitacionRepository;
import pe.com.eclipsesuites.entity.Habitacion;
import pe.com.eclipsesuites.entity.ModalidadTurno;
import pe.com.eclipsesuites.entity.TarifaHabitacion;
import pe.com.eclipsesuites.entity.TarifaHabitacionPK;
import pe.com.eclipsesuites.entity.TipoHabitacion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@Profile({"demo", "default"})
@RequiredArgsConstructor
public class DemoCatalogInitializer implements ApplicationRunner, Ordered {

    /**
     * Siempre primero: los demás sembradores de demo (room service y
     * datos del asistente) deciden si actúan en función de lo que ya
     * existe, así que el orden no puede quedar al azar.
     */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    private static final List<DemoSuite> SUITES = List.of(
            new DemoSuite("BASICA", "Suite Básica",
                    "Una experiencia diferente, con un toque especial para una estadía inolvidable.",
                    "/img/habitaciones/suite-basica.webp", (short) 2,
                    List.of("301", "304", "305", "308", "309", "310", "311", "312",
                            "403", "404", "405", "406", "408", "503", "504", "505", "506"),
                    List.of(50, 80, 120),
                    "Cama matrimonial|Smart TV|Frigobar|Agua caliente|Luces psicodélicas"
                            + "|Espejo pared|Wi-Fi gratis|Ventilador|Netflix"),
            new DemoSuite("JUNIOR", "Suite Junior",
                    "Una habitación que combina sofisticación, confort y un diseño pensado para sorprenderte.",
                    "/img/habitaciones/suite-junior.webp", (short) 2,
                    List.of("313", "314", "315", "317", "508"),
                    List.of(60, 90, 140),
                    "Cama matrimonial|Smart TV|Frigobar|Agua caliente|Luces psicodélicas"
                            + "|Wi-Fi gratis|Ventilador|Vista a la calle|Sillón tántrico|Netflix"),
            new DemoSuite("PANORAMICA", "Suite Panorámica",
                    "Vive una experiencia única con vistas que inspiran y un ambiente para desconectarte.",
                    "/img/habitaciones/suite-panoramica.jpg", (short) 2,
                    List.of("302", "316", "318", "402", "502", "509", "510", "512"),
                    List.of(80, 120, 170),
                    "Cama matrimonial|Smart TV|Frigobar|Agua caliente|Luces psicodélicas"
                            + "|Wi-Fi gratis|Ventilador|Vista a la calle|Sillón tántrico"
                            + "|Espejo pared|Butacas y mesa|Netflix"),
            new DemoSuite("ROJA", "Suite Roja",
                    "Un ambiente intenso y provocador, diseñado para una experiencia atrevida y exclusiva.",
                    "/img/habitaciones/suite-roja.jpg", (short) 2, List.of("401", "407"),
                    List.of(100, 150, 180),
                    "Cama matrimonial|Smart TV|Frigobar|Agua caliente|Luces psicodélicas"
                            + "|Wi-Fi gratis|Ventilador|Sillón tántrico|Netflix"),
            new DemoSuite("JACUZZI", "Suite Jacuzzi",
                    "Sumérgete en el lujo y la relajación; cada detalle ofrece una experiencia incomparable.",
                    "/img/habitaciones/suite-jacuzzi.webp", (short) 2, List.of("303", "306"),
                    List.of(120, 160, 190),
                    "Jacuzzi|Cama matrimonial|Smart TV|Frigobar|Agua caliente"
                            + "|Luces psicodélicas|Wi-Fi gratis|Ventilador|Netflix"),
            new DemoSuite("PRESIDENCIAL", "Suite Presidencial",
                    "Lujo, amplitud y detalles premium se combinan para brindar momentos memorables.",
                    "/img/habitaciones/suite-presidencial.jpg", (short) 2,
                    List.of("409", "410", "411", "412"),
                    List.of(160, 200, 260),
                    "Jacuzzi|Cama matrimonial|Smart TV|Frigobar|Agua caliente"
                            + "|Luces psicodélicas|Wi-Fi gratis|Ventilador|Vista a la calle"
                            + "|Sillón tántrico|Butacas y mesa|Netflix"),
            new DemoSuite("SAUNA_JACUZZI", "Sauna con Jacuzzi",
                    "Relájate en un espacio donde el calor y el confort se unen para una experiencia envolvente.",
                    "/img/habitaciones/sauna-jacuzzi.jpg", (short) 2, List.of("501"),
                    List.of(150, 200, 250),
                    "Jacuzzi|Cama matrimonial|Smart TV|Frigobar|Agua caliente"
                            + "|Luces psicodélicas|Wi-Fi gratis|Ventilador|Sillón tántrico"
                            + "|Butacas y mesa|Netflix")
    );

    private final TipoHabitacionRepository tipoHabitacionRepository;
    private final ModalidadTurnoRepository modalidadTurnoRepository;
    private final TarifaHabitacionRepository tarifaHabitacionRepository;
    private final HabitacionRepository habitacionRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (habitacionRepository.count() > 0) {
            actualizarImagenesPublicadas();
            log.info("Se conserva el inventario existente; el catálogo oficial solo se carga "
                    + "en bases sin habitaciones. Se actualizaron únicamente las imágenes de suites.");
            return;
        }

        List<ModalidadTurno> modalidades = List.of(
                obtenerOCrearModalidad("4 horas", "4.00", LocalTime.of(18, 0),
                        LocalTime.of(22, 0), false),
                obtenerOCrearModalidad("6 horas", "6.00", LocalTime.of(18, 0),
                        LocalTime.MIDNIGHT, true),
                obtenerOCrearModalidad("12 horas", "12.00", LocalTime.of(18, 0),
                        LocalTime.of(6, 0), true)
        );

        for (DemoSuite demoSuite : SUITES) {
            TipoHabitacion tipo = obtenerOCrearSuite(demoSuite);
            crearTarifasDemo(tipo, modalidades, demoSuite.precios());
            demoSuite.habitaciones().forEach(numero -> crearHabitacionDemo(tipo, numero));
        }

        log.info("Catálogo de demostración listo: {} suites, {} modalidades y tarifas configuradas.",
                SUITES.size(), modalidades.size());
    }

    private void actualizarImagenesPublicadas() {
        for (DemoSuite demoSuite : SUITES) {
            tipoHabitacionRepository.findByCodTipo(demoSuite.codigo()).ifPresent(tipo -> {
                if (!demoSuite.imagen().equals(tipo.getGaleriaFotos())) {
                    tipo.setGaleriaFotos(demoSuite.imagen());
                    tipoHabitacionRepository.save(tipo);
                }
            });
        }
    }

    private ModalidadTurno obtenerOCrearModalidad(String nombre, String duracion,
                                                   LocalTime inicio, LocalTime fin,
                                                   boolean permiteAmanecida) {
        return modalidadTurnoRepository.findByNombreTurno(nombre)
                .orElseGet(() -> modalidadTurnoRepository.save(ModalidadTurno.builder()
                        .nombreTurno(nombre)
                        .duracionHoras(new BigDecimal(duracion))
                        .horaInicioFija(inicio)
                        .horaFinFija(fin)
                        .permiteAmanecida(permiteAmanecida)
                        .build()));
    }

    private TipoHabitacion obtenerOCrearSuite(DemoSuite demoSuite) {
        return tipoHabitacionRepository.findByCodTipo(demoSuite.codigo())
                .map(tipo -> {
                    tipo.setNombreTematico(demoSuite.nombre());
                    tipo.setDescripcionTematica(demoSuite.descripcion());
                    tipo.setGaleriaFotos(demoSuite.imagen());
                    tipo.setCapacidadMaxima(demoSuite.capacidad());
                    tipo.setAmenidades(demoSuite.amenidades());
                    return tipoHabitacionRepository.save(tipo);
                })
                .orElseGet(() -> tipoHabitacionRepository.save(TipoHabitacion.builder()
                        .codTipo(demoSuite.codigo())
                        .nombreTematico(demoSuite.nombre())
                        .descripcionTematica(demoSuite.descripcion())
                        .galeriaFotos(demoSuite.imagen())
                        .capacidadMaxima(demoSuite.capacidad())
                        .amenidades(demoSuite.amenidades())
                        .build()));
    }

    private void crearTarifasDemo(TipoHabitacion tipo, List<ModalidadTurno> modalidades,
                                  List<Integer> precios) {
        LocalDate vigenciaDesde = LocalDate.now().minusDays(1);
        LocalDate vigenciaHasta = LocalDate.now().plusYears(5);
        for (int index = 0; index < modalidades.size(); index++) {
            ModalidadTurno modalidad = modalidades.get(index);
            TarifaHabitacionPK tarifaId = new TarifaHabitacionPK(tipo.getId(), modalidad.getId());
            BigDecimal precio = BigDecimal.valueOf(precios.get(index));
            TarifaHabitacion existente = tarifaHabitacionRepository.findById(tarifaId)
                    .orElse(null);
            if (existente != null) {
                existente.setPrecioEstadiaBase(precio);
                existente.setCostoHoraAdicional(BigDecimal.ZERO);
                existente.setEsTarifaFinSemana(false);
                existente.setVigenciaDesde(vigenciaDesde);
                existente.setVigenciaHasta(vigenciaHasta);
                tarifaHabitacionRepository.save(existente);
                continue;
            }
            tarifaHabitacionRepository.save(TarifaHabitacion.builder()
                    .id(tarifaId)
                    .tipoHabitacion(tipo)
                    .modalidadTurno(modalidad)
                    .precioEstadiaBase(precio)
                    .costoHoraAdicional(BigDecimal.ZERO)
                    .esTarifaFinSemana(false)
                    .vigenciaDesde(vigenciaDesde)
                    .vigenciaHasta(vigenciaHasta)
                    .build());
        }
    }

    private void crearHabitacionDemo(TipoHabitacion tipo, String numeroHabitacion) {
        if (habitacionRepository.findByNumHabitacion(numeroHabitacion).isPresent()) {
            return;
        }
        OffsetDateTime ahora = OffsetDateTime.now();
        habitacionRepository.save(Habitacion.builder()
                .tipoHabitacion(tipo)
                .numHabitacion(numeroHabitacion)
                .piso(Short.parseShort(numeroHabitacion.substring(0, 1)))
                .estadoRack("LIBRE")
                .tokenQrDinamico("demo-" + UUID.randomUUID())
                .fechaExpiracionToken(ahora.plusYears(1))
                .bloqueoTemporalHasta(ahora.minusDays(1))
                .build());
    }

    private record DemoSuite(String codigo, String nombre,
                             String descripcion, String imagen, short capacidad,
                             List<String> habitaciones,
                             List<Integer> precios,
                             String amenidades) {
    }
}
