package pe.com.eclipsesuites.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.ActiveProfiles;
import pe.com.eclipsesuites.dao.HabitacionRepository;
import pe.com.eclipsesuites.dao.ModalidadTurnoRepository;
import pe.com.eclipsesuites.dao.TarifaHabitacionRepository;
import pe.com.eclipsesuites.dao.TipoHabitacionRepository;
import pe.com.eclipsesuites.entity.Habitacion;
import pe.com.eclipsesuites.entity.TarifaHabitacionPK;
import pe.com.eclipsesuites.entity.TipoHabitacion;
import pe.com.eclipsesuites.service.IReservaService;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:siweb_catalogo;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
@ActiveProfiles("demo")
class DemoCatalogInitializerTest {

    @Autowired
    private TipoHabitacionRepository tipoHabitacionRepository;

    @Autowired
    private ModalidadTurnoRepository modalidadTurnoRepository;

    @Autowired
    private TarifaHabitacionRepository tarifaHabitacionRepository;

    @Autowired
    private HabitacionRepository habitacionRepository;

    @Autowired
    private DemoCatalogInitializer catalogInitializer;

    @Autowired
    private IReservaService reservaService;

    @Test
    @Transactional
    void demoProfileSeedsSuitesRatesAndRooms() {
        var suites = tipoHabitacionRepository.findAll();

        assertThat(suites).hasSize(8);
        assertThat(suites).extracting(TipoHabitacion::getNombreTematico)
                .containsExactlyInAnyOrder(
                        "Suite Básica",
                        "Suite Junior",
                        "Suite Panorámica",
                        "Suite Roja",
                        "Suite Jacuzzi",
                        "Sauna con Jacuzzi",
                        "Suite Presidencial",
                        "Suite Eclipse Demo");
        assertThat(modalidadTurnoRepository.findAll()).hasSize(3);
        assertThat(tarifaHabitacionRepository.findAll()).hasSize(21);
        assertThat(habitacionRepository.findAll()).hasSize(40);
        assertThat(suites).allSatisfy(suite ->
                assertThat(habitacionRepository.countByTipoHabitacionId(suite.getId())).isPositive());
        assertThat(habitacionRepository.findAll())
                .extracting(Habitacion::getNumHabitacion)
                .containsExactlyInAnyOrder(
                        "301", "304", "305", "308", "309", "310", "311", "312",
                        "403", "404", "405", "406", "408", "503", "504", "505", "506",
                        "313", "314", "315", "317", "508",
                        "302", "316", "318", "402", "502", "509", "510", "512",
                        "401", "407", "303", "306", "409", "410", "411", "412",
                        "501", "101");
        assertThat(habitacionRepository.findByNumHabitacion("301").orElseThrow()
                .getTipoHabitacion().getCodTipo()).isEqualTo("BASICA");
        assertThat(habitacionRepository.findByNumHabitacion("301").orElseThrow()
                .getPiso()).isEqualTo((short) 3);
    }

    @Test
    void catalogoPublicoSoloExponeLasSieteCategoriasDelHotel() {
        assertThat(reservaService.listarTiposHabitacion())
                .hasSize(7)
                .extracting(TipoHabitacion::getCodTipo)
                .containsExactlyInAnyOrder("BASICA", "JUNIOR", "PANORAMICA", "ROJA",
                        "JACUZZI", "PRESIDENCIAL", "SAUNA_JACUZZI");
    }

    @Test
    @Transactional
    void demoSeedActualizaImagenesPeroConservaDatosEInventarioExistente() {
        TipoHabitacion basica = tipoHabitacionRepository.findByCodTipo("BASICA").orElseThrow();
        basica.setNombreTematico("Nombre existente");
        basica.setGaleriaFotos("/img/imagen-anterior.webp");
        tipoHabitacionRepository.saveAndFlush(basica);
        var tarifa = tarifaHabitacionRepository.findById(
                new TarifaHabitacionPK(basica.getId(), modalidadTurnoRepository
                        .findByNombreTurno("4 horas").orElseThrow().getId())).orElseThrow();
        tarifa.setPrecioEstadiaBase(new BigDecimal("999.00"));
        tarifaHabitacionRepository.saveAndFlush(tarifa);
        long habitacionesAntes = habitacionRepository.count();
        String tipoHabitacion301Antes = habitacionRepository.findByNumHabitacion("301")
                .orElseThrow().getTipoHabitacion().getCodTipo();

        catalogInitializer.run(new DefaultApplicationArguments(new String[0]));

        assertThat(tipoHabitacionRepository.findByCodTipo("BASICA").orElseThrow()
                .getNombreTematico()).isEqualTo("Nombre existente");
        assertThat(tipoHabitacionRepository.findByCodTipo("BASICA").orElseThrow()
                .getGaleriaFotos()).isEqualTo("/img/habitaciones/suite-basica.webp");
        assertThat(tarifaHabitacionRepository.findById(tarifa.getId()).orElseThrow()
                .getPrecioEstadiaBase()).isEqualByComparingTo("999.00");
        assertThat(habitacionRepository.count()).isEqualTo(habitacionesAntes);
        assertThat(habitacionRepository.findByNumHabitacion("301").orElseThrow()
                .getTipoHabitacion().getCodTipo()).isEqualTo(tipoHabitacion301Antes);
    }

    @Test
    void demoProfileSeedsAmenitiesAndOfficialPrices() {
        var suites = tipoHabitacionRepository.findAll();
        assertThat(suites).allSatisfy(suite ->
                assertThat(suite.getAmenidades()).isNotBlank());

        assertThat(precioDe("BASICA", "4 horas")).isEqualByComparingTo("50.00");
        assertThat(precioDe("JUNIOR", "6 horas")).isEqualByComparingTo("90.00");
        assertThat(precioDe("PANORAMICA", "12 horas")).isEqualByComparingTo("170.00");
        assertThat(precioDe("ROJA", "4 horas")).isEqualByComparingTo("100.00");
        assertThat(precioDe("JACUZZI", "6 horas")).isEqualByComparingTo("160.00");
        assertThat(precioDe("SAUNA_JACUZZI", "12 horas")).isEqualByComparingTo("250.00");
        assertThat(precioDe("PRESIDENCIAL", "12 horas")).isEqualByComparingTo("260.00");
    }

    private BigDecimal precioDe(String codTipo, String nombreModalidad) {
        Integer tipoId = tipoHabitacionRepository.findByCodTipo(codTipo)
                .orElseThrow()
                .getId();
        Integer modalidadId = modalidadTurnoRepository.findByNombreTurno(nombreModalidad)
                .orElseThrow()
                .getId();
        return tarifaHabitacionRepository
                .findById(new TarifaHabitacionPK(tipoId, modalidadId))
                .orElseThrow()
                .getPrecioEstadiaBase();
    }
}
