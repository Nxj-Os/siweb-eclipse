package pe.com.eclipsesuites.config;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;

import pe.com.eclipsesuites.service.IEmpleadoAuthService;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // SEGURIDAD PARA API REST
    @Bean
    @Order(1)
    public SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http,
            IEmpleadoAuthService empleadoAuthService
    ) throws Exception {

        http
            .securityMatcher("/api/**")
            .csrf(csrf -> csrf
                .csrfTokenRepository(
                    CookieCsrfTokenRepository.withHttpOnlyFalse()
                )
                .csrfTokenRequestHandler(
                    new SpaCsrfTokenRequestHandler()
                )
            )
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/api/auth/login",
                    "/api/auth/client/login",
                    "/api/auth/client/register",
                    "/api/auth/client/disponibilidad",
                    "/api/auth/client/dni/lookup",
                    "/api/auth/csrf",
                    "/api/catalogo",
                    "/api/catalogo/**",
                    "/api/chatbot/catalogo",
                    "/api/chatbot/mensaje",
                    "/api/chatbot/historico",
                    "/api/chatbot/estado",
                    "/api/chatbot/reiniciar"
                ).permitAll()
                .requestMatchers("/api/empleado/**").hasAnyRole("ADMIN", "RECEPCION", "LIMPIEZA", "ROOMSERVICE")
                .requestMatchers(
                    "/api/auth/client/perfil",
                    "/api/auth/client/reservas",
                    "/api/auth/client/reservas/**",
                    "/api/auth/client/cuenta"
                ).hasRole("CLIENTE")
                // La página y la API son públicas; la carta y los pedidos
                // se autorizan por estadía activa o por QR vigente.
                .requestMatchers(HttpMethod.GET,
                        "/api/roomservice/menu",
                        "/api/roomservice/acceso",
                        "/api/roomservice/pedidos/*").permitAll()
                .requestMatchers(HttpMethod.POST,
                        "/api/roomservice/pedidos").permitAll()
                // Listado de comandas: solo el sistema de empleado.
                .requestMatchers(HttpMethod.GET,
                        "/api/roomservice/pedidos")
                        .hasAnyRole("ROOMSERVICE", "RECEPCION", "ADMIN")
                // Forzar estado de comanda: solo el sistema de empleado.
                .requestMatchers(HttpMethod.PATCH,
                        "/api/roomservice/pedidos/*/estado")
                        .hasAnyRole("ROOMSERVICE", "RECEPCION", "ADMIN")
                .anyRequest().authenticated()
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(
                    apiAuthenticationEntryPoint()
                )
                .accessDeniedHandler(
                    apiAccessDeniedHandler()
                )
            )
            .logout(logout -> logout
                .logoutUrl("/api/auth/logout")
                .logoutSuccessHandler(
                    (request, response, authentication) ->
                        escribirJson(
                            response,
                            HttpServletResponse.SC_OK,
                            "{\"mensaje\":\"Sesión cerrada\"}"
                        )
                )
            )
            .userDetailsService(empleadoAuthService);

        return http.build();
    }

    // SEGURIDAD PARA PAGINAS WEB
    @Bean
    @Order(2)
    public SecurityFilterChain webSecurityFilterChain(
            HttpSecurity http,
            IEmpleadoAuthService empleadoAuthService
    ) throws Exception {

        http
            .authorizeHttpRequests(auth -> auth

                .requestMatchers(
                    "/",
                    "/index.html",
                    "/login",
                    "/registro",
                    "/asistente",
                    "/error",
                    "/css/**",
                    "/js/**",
                    "/images/**",
                    "/img/**",
                    "/webjars/**",
                    "/favicon.ico",
                    "/catalogo",
                    "/catalogo/**",
                    "/menu-suite"
                ).permitAll()

                .requestMatchers("/cliente/**")
                .hasRole("CLIENTE")

                .requestMatchers("/admin/**", "/reportes/**")
                .hasRole("ADMIN")

                .requestMatchers("/recepcion/**")
                .hasAnyRole("RECEPCION", "ADMIN")

                .requestMatchers("/roomservice/**")
                .hasAnyRole("ROOMSERVICE", "ADMIN")

                .requestMatchers(
                    "/empleado/admin",
                    "/empleado/reportes"
                ).hasRole("ADMIN")

                .requestMatchers(
                    "/empleado/recepcion",
                    "/empleado/checkout"
                ).hasAnyRole("RECEPCION", "ADMIN")

                .requestMatchers(
                    "/empleado/limpieza",
                    "/empleado/averias"
                ).hasAnyRole("LIMPIEZA", "ADMIN")

                .requestMatchers("/empleado/extension")
                .hasAnyRole("ROOMSERVICE", "ADMIN")
                .requestMatchers("/empleado/roomservice")
                .hasAnyRole("RECEPCION", "ROOMSERVICE", "ADMIN")

                .requestMatchers("/empleado/agenda", "/empleado/perfil")
                .hasAnyRole("ADMIN", "RECEPCION", "LIMPIEZA", "ROOMSERVICE")

                // APIs JSON del portal del empleado (rack, calendario):
                // mismos roles que /api/empleado/**, pero resueltas en la
                // cadena web porque su ruta no empieza con /api/.
                .requestMatchers("/empleado/api/checkout/**")
                .hasAnyRole("RECEPCION", "ADMIN")
                .requestMatchers("/empleado/api/limpieza/**")
                .hasAnyRole("LIMPIEZA", "ADMIN")
                .requestMatchers("/empleado/api/roomservice/**")
                .hasAnyRole("ROOMSERVICE", "RECEPCION", "ADMIN")
                .requestMatchers("/empleado/api/habitaciones/**")
                .hasAnyRole("RECEPCION", "ADMIN")
                .requestMatchers("/empleado/api/**")
                .hasAnyRole("ADMIN", "RECEPCION", "LIMPIEZA", "ROOMSERVICE")

                .requestMatchers("/empleado")
                .hasAnyRole(
                    "ADMIN",
                    "RECEPCION",
                    "LIMPIEZA",
                    "ROOMSERVICE"
                )

                .anyRequest().authenticated()
            )

            .formLogin(form -> form
                .loginPage("/login")
                .successHandler(
                    (request, response, authentication) -> {

                        boolean esEmpleado = authentication
                            .getAuthorities()
                            .stream()
                            .anyMatch(a ->
                                a.getAuthority().equals("ROLE_ADMIN") ||
                                a.getAuthority().equals("ROLE_RECEPCION") ||
                                a.getAuthority().equals("ROLE_LIMPIEZA") ||
                                a.getAuthority().equals("ROLE_ROOMSERVICE")
                            );

                        if (esEmpleado) {
                            response.sendRedirect(
                                request.getContextPath() + "/empleado"
                            );
                        } else {
                            // El inicio real es la portada, no el catálogo de suites.
                            response.sendRedirect(
                                request.getContextPath() + "/"
                            );
                        }
                    }
                )
                .permitAll()
            )

            .exceptionHandling(ex -> ex
                .defaultAuthenticationEntryPointFor(
                    new LoginUrlAuthenticationEntryPoint("/login?tipo=cliente"),
                    request -> esRutaCliente(request.getRequestURI(), request.getContextPath())
                )
                .accessDeniedHandler((request, response, exception) -> {
                    if (esRutaCliente(request.getRequestURI(), request.getContextPath())) {
                        response.sendRedirect(
                            request.getContextPath() + "/login?tipo=cliente"
                        );
                        return;
                    }
                    new AccessDeniedHandlerImpl().handle(request, response, exception);
                })
            )

            .logout(logout -> logout
                .logoutUrl("/logout")
                // Tras cerrar sesión (empleado o cliente) se vuelve a la portada,
                // no al login que por defecto muestra el modo cliente.
                .logoutSuccessUrl("/")
            )

            .userDetailsService(empleadoAuthService);

        return http.build();
    }

    private boolean esRutaCliente(String requestUri, String contextPath) {
        String ruta = requestUri.substring(contextPath.length());
        return ruta.equals("/cliente") || ruta.startsWith("/cliente/");
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    private static final class SpaCsrfTokenRequestHandler
            implements org.springframework.security.web.csrf.CsrfTokenRequestHandler {

        private final org.springframework.security.web.csrf.CsrfTokenRequestHandler plainHandler =
            new org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler();

        @Override
        public void handle(
                jakarta.servlet.http.HttpServletRequest request,
                jakarta.servlet.http.HttpServletResponse response,
                java.util.function.Supplier<org.springframework.security.web.csrf.CsrfToken> deferredCsrfToken
        ) {
            plainHandler.handle(request, response, deferredCsrfToken);
            deferredCsrfToken.get().getToken();
        }

        @Override
        public String resolveCsrfTokenValue(
                jakarta.servlet.http.HttpServletRequest request,
                org.springframework.security.web.csrf.CsrfToken csrfToken
        ) {
            return plainHandler.resolveCsrfTokenValue(
                request,
                csrfToken
            );
        }
    }

    private AuthenticationEntryPoint apiAuthenticationEntryPoint() {
        return (request, response, exception) ->
            escribirJson(
                response,
                HttpServletResponse.SC_UNAUTHORIZED,
                "{\"timestamp\":\"" + OffsetDateTime.now() +
                "\",\"status\":401," +
                "\"error\":\"No autenticado\"," +
                "\"mensaje\":\"Debe iniciar sesión para acceder a este recurso\"}"
            );
    }

    private AccessDeniedHandler apiAccessDeniedHandler() {
        return (request, response, exception) ->
            escribirJson(
                response,
                HttpServletResponse.SC_FORBIDDEN,
                "{\"timestamp\":\"" + OffsetDateTime.now() +
                "\",\"status\":403," +
                "\"error\":\"Acceso denegado\"," +
                "\"mensaje\":\"No tiene permisos para acceder a este recurso\"}"
            );
    }

    private void escribirJson(
            HttpServletResponse response,
            int status,
            String json
    ) throws java.io.IOException {

        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(
            StandardCharsets.UTF_8.name()
        );
        response.getWriter().write(json);
    }
}
