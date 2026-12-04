package pe.com.eclipsesuites.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;
import pe.com.eclipsesuites.dao.EmpleadoRepository;
import pe.com.eclipsesuites.dao.RolEmpleadoRepository;
import pe.com.eclipsesuites.entity.Empleado;
import pe.com.eclipsesuites.entity.RolEmpleado;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DataInitializerTest {

    @Mock
    private RolEmpleadoRepository rolEmpleadoRepository;

    @Mock
    private EmpleadoRepository empleadoRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    void creaCadaCuentaConfiguradaSinExigirLasDemasContrasenas() throws Exception {
        when(rolEmpleadoRepository.findByNombreRol(anyString())).thenReturn(Optional.empty());
        when(rolEmpleadoRepository.save(any(RolEmpleado.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(empleadoRepository.existsByUsernameLogin(anyString())).thenReturn(false);
        when(empleadoRepository.save(any(Empleado.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(passwordEncoder.encode(anyString())).thenReturn("hash");

        MockEnvironment environment = new MockEnvironment()
                .withProperty("APP_SEED_RECEPCION_PASSWORD", "recepcion-segura")
                .withProperty("APP_SEED_LIMPIEZA_PASSWORD", "limpieza-segura")
                .withProperty("APP_SEED_ROOMSERVICE_PASSWORD", "roomservice-segura");
        DataInitializer initializer = new DataInitializer(
                rolEmpleadoRepository, empleadoRepository, passwordEncoder, environment);

        initializer.inicializarDatos().run(new String[0]);

        ArgumentCaptor<Empleado> empleados = ArgumentCaptor.forClass(Empleado.class);
        verify(empleadoRepository, times(3)).save(empleados.capture());
        assertEquals(
                List.of("recepcion1", "limpieza1", "roomservice1"),
                empleados.getAllValues().stream().map(Empleado::getUsernameLogin).toList());
        assertEquals(
                List.of("RECEPCION", "LIMPIEZA", "ROOMSERVICE"),
                empleados.getAllValues().stream().map(e -> e.getRol().getNombreRol()).toList());
    }
}
