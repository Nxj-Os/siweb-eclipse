# AGENTS.md

Single-module Spring Boot 4 monolith (hotel management), Java 21, Maven Wrapper. Package root: `src/main/java/pe/com/eclipsesuites` (entrypoint `SiwebEclipseApplication`). Code identifiers, comments, logs, docs and commit messages are in Spanish — match that when writing code or commits.

## Commands

Maven is not installed globally; always use the wrapper from the repo root:

- Compile: `.\mvnw.cmd compile` (`./mvnw compile` on Unix)
- Full test suite (the only verification gate): `.\mvnw.cmd test`
- Single test class: `.\mvnw.cmd test "-Dtest=PasswordPolicyTest"`; add a method with `-Dtest=PasswordPolicyTest#nombreMetodo`
- Run without PostgreSQL: `$env:SPRING_PROFILES_ACTIVE = "demo"; .\mvnw.cmd spring-boot:run`, then open http://localhost:8080
- No linter, formatter or typecheck plugins are configured, and there are no CI workflows (`.github/` holds only tool hook scripts). Green `mvnw test` = done.

## Gotchas that will cost you time

- **22 files are 0-byte placeholders** under `src/`: notably `RackController` (the real rack uses `EmpleadoHabitacionesApiController`), `IFacturacionService`/`FacturacionServiceImpl`, `ExtensionTurnoRepository`/`ExtensionRequestDTO`/`ExtensionTurno`, `CacheConfig`, `RackSuiteResponseDTO`, `LiquidacionResponseDTO`, `rack-interactivo.js`, `rack-estilos.css`, fragments and three test stubs. `CheckoutController`, `OperacionesController`, `AveriasController`, `LimpiezaServiceImpl` and `reservas` are now real, so do not repeat the old empty-class note. `ARCHITECTURE.md` tracks what is stubbed — read it before wiring anything to a "service".
- **Implemented so far**: auth, catálogo/reservas, chatbot, room service end to end, and the employee portal: rack + calendar (`/empleado/recepcion`), manual check-out (`/empleado/checkout`), turnaround (`/empleado/limpieza`), incidents (`/empleado/averias`), room-service stock in `/empleado/roomservice`, and the unified feed `GET /api/empleado/novedades` (reservas, comandas, `CHECKOUT`, `LIMPIEZA`, `AVERIA`) consumed by `empleado-notificaciones.js` on every portal page. Each notice has `enlace` and a «Ver» button; deep links are `?reserva=`, `?comanda=`, `?orden=` and `?inc=`. `registrarCheckIn` marks the suite `OCUPADA` and binds `habitacion.tokenQrDinamico`; `POST /cliente/reservas/{id}/check-in` is the guest entry point. Reservations are created `CONFIRMADA` with a QR immediately by default (`app.reserva.pago-directo=true` / `APP_RESERVA_PAGO_DIRECTO`); `false` restores `PENDIENTE_PAGO`. Check-in is allowed early as long as the stay has not ended. Active routes and JSON contracts are in `README.md`.
- **QR columns are NOT NULL**: `Habitacion.tokenQrDinamico` and `fechaExpiracionToken` cannot be set to `null`. Check-out/cancel must invalidate by setting `fechaExpiracionToken = OffsetDateTime.now().minusSeconds(1)` and keeping the token; `ReservaServiceTest` guards this.
- **Web-chain CSRF for the portal**: `/empleado/api/**` is served by the web chain, so pages hide `_csrf` and JS sends `X-CSRF-TOKEN`. Only `/api/**` uses the `XSRF-TOKEN` cookie + `X-XSRF-TOKEN` header. `SecurityConfig` gives checkout ADMIN/RECEPCION, limpieza/averías ADMIN/LIMPIEZA, stock ADMIN/ROOMSERVICE, then a generic 4-role fallback for `/empleado/api/**`; the page `/empleado/averias` itself is ADMIN/LIMPIEZA.
- **Endpoint collision**: `GET /api/empleado/notificaciones` belongs to `AgendaEmpleadoController` (feed `List<AgendaNotificacion>` used by `static/js/agenda-eclipse.js`). Mapping the new feed there too causes an application-context `Ambiguous mapping` failure; keep it at `/api/empleado/novedades`.
- **Two security chains** in `config/SecurityConfig.java`: `/api/**` (Order 1, JSON 401/403, CSRF via `CookieCsrfTokenRepository`) and the web chain (Order 2, form login). CSRF applies to API POSTs, so MockMvc tests need `.with(csrf())`, and `@WebMvcTest` slices need `@Import(SecurityConfig.class)` plus `@MockitoBean` for each service — copy the pattern from `controller/*Test.java`.
- **Boot 4 test imports differ from Boot 3**: slices live in `org.springframework.boot.webmvc.test.autoconfigure.*` (`WebMvcTest`, `AutoConfigureMockMvc`) and use `@MockitoBean`, not `@MockBean`.
- **Schema management varies by profile**: Neon is the default profile and has `ddl-auto=none`; explicitly activating `default` selects local PostgreSQL with `ddl-auto=update`; `demo` and tests use `create-drop`. No Flyway/Liquibase. Do not enable automatic DDL against Neon.
- **Tests must not touch external PostgreSQL**: `SiwebEclipseApplicationTests`, `ChatbotApiIntegrationTest` and `DemoCatalogInitializerTest` declare H2 inline via `@SpringBootTest(properties = {...})`; there is no `src/test/resources`. The root `application.properties` imports `.env`, so a test without an inline H2 datasource can connect to the real Neon database. Keep tests isolated.
- **Expected test-log noise** (harmless, do not chase): Mockito dynamic-agent warning, the "generated security password" banner, and the two-`UserDetailsService` warning. (`Habitacion`'s old `columnDefinition = "timestamptz"` used to break H2 DDL; it was removed so all tables — including `habitacion` — now create fine in H2 while PostgreSQL still gets `timestamp with time zone`.)
- **`MxRecordVerifier` performs real DNS lookups** (`DnsMxRecordVerifier`). Any context-loading test must replace it with `@MockitoBean MxRecordVerifier` (see `SiwebEclipseApplicationTests`) or registration tests hit the network.

## Profiles and seed data

- Default profile → Neon PostgreSQL, configured by `NEON_DATASOURCE_URL`, `NEON_DATASOURCE_USERNAME` and `NEON_DATASOURCE_PASSWORD` in the ignored root `.env`; schema DDL is disabled. Explicit profile `default` → local PostgreSQL `localhost:5432/siweb_eclipse`, user `postgres`, password required from `SPRING_DATASOURCE_PASSWORD`. Never commit real secrets.
- `demo` → in-memory H2, `create-drop`; all data disappears when the JVM stops.
- `dev`/`demo`/explicit `default` activate `config/DataInitializer`: roles are always created, but employee seed accounts are gated by their environment passwords. Existing accounts are never modified. `config/DemoCatalogInitializer` (`demo`/explicit `default`) seeds catalog data. `config/RoomServiceDataInitializer` seeds the room-service demo only in its declared `demo`/`dev`/`default` profiles. Neon is not a seed profile and must not be initialized with demo data. `config/ChatbotDemoDataInitializer` (`demo`/`dev`) only acts when the DB is empty.
- `prod` → session cookie gets `Secure`; must be served over HTTPS.
- Rate limits (login lockout, availability endpoint) are in-memory per instance and reset on restart; not distributed controls.

## Reference docs

- `README.md` — commands, env setup, routes, JSON contracts, validation rules.
- `ARCHITECTURE.md` — package/layer map, security, entity tables, which modules are non-functional. It is a snapshot; when it disagrees with code, trust the code.
