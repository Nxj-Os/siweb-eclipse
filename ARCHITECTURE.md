# Arquitectura actual de Siweb Eclipse

Este documento describe el código que existe hoy en el workspace. Es una fotografía del estado actual, no un diseño futuro ni una afirmación de que todas las pantallas del hotel estén conectadas.

## Resumen

Siweb Eclipse es una aplicación web monolítica construida con Spring Boot. El backend Java sirve páginas Thymeleaf y recursos estáticos; el navegador usa `auth-login.js` para autenticar y registrar clientes mediante una API JSON. Spring Security administra autenticación basada en sesión y Hibernate/JPA persiste el modelo disponible en PostgreSQL.

El flujo de acceso, registro de clientes, la página `/inicio`, el perfil de usuario del cliente (`/cliente/perfil`) y el asistente conversacional de `/asistente` están implementados. Las áreas de recepción, operaciones y reportes tienen artefactos parciales (plantillas, repositorios o archivos Java vacíos), pero no se deben considerar módulos funcionales de punta a punta.

## Vista de contexto y componentes

```mermaid
flowchart LR
    Usuario --> Browser[Navegador]
    Browser -->|GET páginas| Thymeleaf[Spring MVC y Thymeleaf]
    Browser -->|fetch JSON + X-XSRF-TOKEN| API[/api/auth y /api/chatbot]
    Browser -->|CSS, JS e imágenes| Static[Recursos estáticos]
    Thymeleaf --> Security[Spring Security]
    API --> Security
    Security --> Session[Sesión HTTP]
    API --> Controller[AuthController y ChatbotController]
    Controller --> AuthService[Servicios de autenticación y chatbot]
    AuthService --> Gemini[Cliente HTTP de Gemini]
    AuthService --> Repository[Repositorios Spring Data JPA]
    Repository --> Hibernate[Hibernate / JPA]
    Hibernate --> PostgreSQL[(PostgreSQL)]
    Tests[Pruebas] --> H2[(H2 en memoria)]
```

### Petición típica de autenticación

1. `AuthPageController` sirve `/login` o `/registro` con Thymeleaf.
2. `auth-login.js` pide `GET /api/auth/csrf`; el servidor emite la cookie `XSRF-TOKEN` y entrega el token.
3. El formulario envía JSON por `fetch` con `credentials: same-origin` y el encabezado `X-XSRF-TOKEN`.
4. La cadena de seguridad API verifica CSRF y la autorización antes de que la petición alcance `AuthController`.
5. `AuthController` delega las reglas en `IClienteAuthService` o `IEmpleadoAuthService`; el servicio valida y utiliza repositorios Spring Data JPA.
6. Al autenticar o crear un cliente, el controlador crea/rota el identificador de sesión, guarda el `SecurityContext` y devuelve un DTO JSON.
7. El navegador conserva la sesión y `auth-login.js` redirige a la portada `/` cuando el rol es `CLIENTE` y a `/empleado` con los demás roles. El `successHandler` de la cadena web aplica el mismo criterio para el envío clásico del formulario.

### Petición típica del asistente

1. `AsistentePageController` sirve `/asistente` con Thymeleaf (guía de uso); el widget flotante se carga en la portada, `/inicio` y la propia guía.
2. El JavaScript pide `GET /api/chatbot/estado` y `GET /api/chatbot/catalogo`; el catálogo se arma desde `Habitacion`, `TipoHabitacion` y `TarifaHabitacion`.
3. El formulario envía `POST /api/chatbot/mensaje` con `credentials: same-origin` y `X-XSRF-TOKEN`.
4. `ChatbotController` identifica al usuario por sesión o por la cookie `ECLIPSE_CHAT_SID` (anónima, `HttpOnly`, `SameSite=Lax`, 30 días) y delega en `IChatbotService`.
5. `ChatbotServiceImpl` aplica el límite de mensajes, clasifica la intención, decide el modo (público, cliente o cliente con respaldo) y arma el contexto con el catálogo real y el resumen de la conversación.
6. Según la intención, responde con una respuesta predefinida o llama a `GeminiClient`, que hace una petición HTTP a la API de Gemini con `GEMINI_API_KEY`.
7. Los mensajes se persisten en `conversacion_chatbot` y `mensaje_chatbot`; si la respuesta menciona suites del catálogo, `ChatContextoBuilder.conEnlacesSuites` agrega enlaces `[Ver …](/catalogo/{codTipo})` que la UI pinta como botón.

## Capas y paquetes

Raíz Java: `src/main/java/pe/com/eclipsesuites`.

| Paquete | Archivos Java encontrados | Responsabilidad/estado |
| --- | ---: | --- |
| raíz | 1 | Punto de entrada `SiwebEclipseApplication`. |
| `config` | 8 | Cadenas de seguridad, codificador BCrypt, configuración del chatbot, carga de suites de demo, carta de room service y datos de desarrollo. |
| `controller` | 25 | Rutas API/MVC y manejo de errores. Con contenido: `AuthController`, `AuthPageController`, `CatalogoController`, `ChatbotController`, `AsistentePageController`, `HomeController`, `ClienteReservaController`, `ClientePerfilController`, `ClientePerfilPageController`, `RecepcionReservaController`, `RoomServiceController`, `AgendaEmpleadoController`, `EmpleadoFrontendController`, `EmpleadoNotificacionesApiController`, `EmpleadoHabitacionesApiController`, `EmpleadoPortalController`, `CheckoutController`, `OperacionesController`, `AveriasController`, `StockController`, `MenuSuitePageController`, `ReporteExcelController`, `ReportePanelController` y `GlobalExceptionHandler`. Vacío: `RackController` (el rack real usa `EmpleadoHabitacionesApiController`). |
| `dao` | 23 | Interfaces Spring Data JPA para los datos del hotel, incluidas reservas, órdenes de limpieza, averías, productos y comandas. Vacío: `ExtensionTurnoRepository`. |
| `dto/request` | 14 | Contratos de solicitudes, incluidos login, registro, perfil, comandas, averías y stock. Vacío: `ExtensionRequestDTO`. |
| `dto/response` | 31 | Respuestas JSON, errores, disponibilidad, chatbot, perfil, comandas, checkout, limpieza, averías, stock y `NotificacionEmpleadoDTO` para el tablero del empleado. |
| `entity` | 31 | Modelos Java. Hay 21 clases `@Entity`; la mayoría de archivos vacíos de etapas anteriores ya fueron reemplazados. Sigue vacío `ExtensionTurno`. |
| `service` | 15 | Interfaces de autenticación, catálogo, reservas, room service, reportes, limpieza, averías y stock. Vacío: `IFacturacionService`. |
| `service/impl` | 30 | Reglas de autenticación, reservas, room service, limpieza, averías, stock, reportes y perfil. Vacío: `FacturacionServiceImpl`. |
| `service/gemini` | 3 | Cliente HTTP de Gemini, DTO de turno y excepción de servicio no disponible. |
| `validation` | 3 | Validación de teléfono por país. |
| `util` | 2 | Generador de códigos y constantes SUNAT. |

Las cantidades se obtuvieron contando los archivos `.java` presentes, incluidos los archivos vacíos. No representan funcionalidades terminadas.

### Puntos de entrada actuales

- `SiwebEclipseApplication.main`: inicializa Spring Boot.
- `HomeController`: sirve `/inicio`, la página de suites temáticas con filtros y galería; exige una sesión autenticada y, de lo contrario, redirige a `/login`. Añade `perfilCliente` y `esCliente` para que la cabecera enlace al perfil correcto según el rol. La portada real `/` es `static/index.html` y no requiere sesión.
- `ClientePerfilPageController`: sirve `/cliente/perfil` con los datos del cliente y su historial de reservas.
- `ClientePerfilController`: API de perfil bajo `/api/auth/client` (perfil, reservas, boleta y baja de cuenta).
- `CatalogoController`: sirve `/catalogo` y `/catalogo/{codTipo}` sin sesión y expone `/api/catalogo/**` como JSON público.
- `AuthPageController`: sirve los formularios Thymeleaf de login y registro.
- `AuthController`: API de autenticación bajo `/api/auth`.
- `ChatbotController`: API del asistente bajo `/api/chatbot`.
- `AsistentePageController`: sirve la página pública `/asistente`.
- `ChatbotDemoDataInitializer`: siembra tipos, tarifas y suites con los perfiles `demo`/`dev`.
- `SecurityConfig`: configura una cadena para `/api/**` y otra para las páginas web.
- `src/main/resources/static/index.html`: portada estática servida por Spring Boot.

## Rutas y seguridad

| Método | Ruta | Acceso/resultado |
| --- | --- | --- |
| `GET` | `/` y `/index.html` | Portada estática pública con la galería de suites en vivo (`GET /api/catalogo`) y CTA hacia `/catalogo`. |
| `GET` | `/login` (o `?tipo=cliente`) y `?tipo=empleado` | Formulario público; por defecto es el acceso de huésped; el empleado solo con `tipo=empleado`. |
| `GET` | `/registro` | Formulario público; Thymeleaf incluye los dominios permitidos configurados. |
| `GET` | `/inicio` | Requiere autenticación; página de suites temáticas. La cabecera enlaza a `/cliente/perfil` con `ROLE_CLIENTE` y a `/empleado/perfil` con los demás roles, más «Inicio» (`/`) y «Catálogo público» (`/catalogo`). |
| `GET` | `/catalogo` | Público; lista suites con disponibilidad, precio desde y filtros `q`, `fecha`, `hora`, `modalidadId`, `soloDisponibles` y `orden`. |
| `GET` | `/catalogo/{codTipo}` | Público; ficha de la suite con amenidades, tarifas y habitaciones. |
| `GET` | `/api/catalogo` | Público; la misma lista del catálogo en JSON. |
| `GET` | `/api/catalogo/{codTipo}` | Público; detalle JSON de una suite. |
| `GET` | `/api/catalogo/disponibilidad` | Público; disponibilidad real por fecha, hora y modalidad, con límite de consultas por IP. |
| `GET` | `/cliente/reservas/nueva?tipoId={id}` | Requiere rol `CLIENTE`; permite elegir habitación física, fecha, hora y duración. |
| `GET` | `/cliente/reservas/disponibilidad` | Requiere rol `CLIENTE`; devuelve habitaciones libres para el intervalo solicitado. |
| `POST` | `/cliente/reservas` | Requiere rol `CLIENTE`; con `app.reserva.pago-directo=true` crea la reserva `CONFIRMADA` y su QR sin retención ni pago. Por defecto, retiene cinco minutos y la deja `PENDIENTE_PAGO`. |
| `GET/POST` | `/cliente/reservas/{id}/pago` y `/pagar` | Requiere rol `CLIENTE`; valida localmente marca/longitud de tarjeta y vencimiento, notifica a recepción para validación manual y lleva al detalle de la reserva. El detalle consulta el estado hasta que recepción aprueba o cancela; al aprobar, muestra el QR. No procesa cobros ni envía datos de tarjeta, nombre, CVV o celular; en Yape envía solo el código de aprobación reportado de seis dígitos (no PIN/OTP). |
| `GET` | `/cliente/reservas/{id}/qr` | Requiere rol `CLIENTE`; entrega el QR de una reserva propia confirmada. |
| `GET` | `/cliente/reservas` y `/cliente/reservas/{id}` | Requiere rol `CLIENTE`; lista y muestra únicamente las reservas del cliente autenticado. |
| `GET` | `/cliente/reservas/{id}/estado` | Requiere rol `CLIENTE`; devuelve el estado actual y si el QR ya está disponible para esa reserva. |
| `GET` | `/cliente/reservas/{id}/extensiones/disponibilidad` | Requiere rol `CLIENTE`; consulta en demo la disponibilidad y el precio del intervalo de ampliación. |
| `GET/POST` | `/cliente/reservas/{id}/extensiones/**` | Requiere rol `CLIENTE`; en demo permite ampliar tras check-in, con duraciones personalizadas cotizadas desde la tarifa de 4 horas. |
| `POST` | `/cliente/reservas/{id}/cancelar` | Requiere rol `CLIENTE`; permite cancelar una reserva pendiente propia. |
| `GET` | `/recepcion/reservas` | Requiere rol `RECEPCION` o `ADMIN`; se renderiza con el layout `employee-portal` del portal del empleado (sidebar + novedades). Lista pagos pendientes y reservas que esperan check-in; el escáner QR usa la cámara en la misma página. |
| `POST` | `/recepcion/reservas/check-in` | Requiere rol `RECEPCION` o `ADMIN`; valida el token QR y registra el ingreso. AJAX (`Accept: application/json`) recibe `{ok,mensaje}`. |
| `POST` | `/recepcion/reservas/{id}/confirmar` y `/cancelar` | Requiere rol `RECEPCION` o `ADMIN`; valida manualmente los pagos del perfil normal o cancela la solicitud; AJAX recibe `{ok,mensaje}`. |
| `GET` | `/api/auth/csrf` | Público; emite el token CSRF sin caché. |
| `GET` | `/api/auth/client/disponibilidad` | Público; verifica correo/documento/teléfono y limita consultas por IP. |
| `POST` | `/api/auth/login` | Login de empleado; CSRF requerido. |
| `POST` | `/api/auth/client/register` | Registro e inicio de sesión de cliente; CSRF requerido. |
| `POST` | `/api/auth/client/login` | Login de cliente; CSRF requerido. |
| `GET` | `/api/auth/me` | Requiere sesión de empleado. |
| `GET` | `/api/auth/client/me` | Requiere sesión de cliente. |
| `GET` | `/cliente/perfil` | Requiere rol `CLIENTE`; página con información, historial, edición y borrado de cuenta. |
| `GET` | `/api/auth/client/perfil` | Requiere rol `CLIENTE`; datos del cliente, reserva activa y total de reservas. |
| `PUT` | `/api/auth/client/perfil` | Requiere rol `CLIENTE` y CSRF; actualiza nombre, apellido, teléfono E.164 y edad. |
| `GET` | `/api/auth/client/reservas` | Requiere rol `CLIENTE`; historial de reservas en JSON. |
| `GET` | `/api/auth/client/reservas/{id}/boleta` | Requiere rol `CLIENTE`; boleta de una reserva propia con subtotal, IGV 18 % y total. |
| `DELETE` | `/api/auth/client/cuenta` | Requiere rol `CLIENTE` y CSRF; desactiva la cuenta y invalida la sesión. |
| `POST` | `/api/auth/logout` y `/logout` | Filtros de logout de Spring Security; CSRF requerido. El logout web redirige a la portada `/`. |
| `GET` | `/asistente` | Público; guía de uso a pantalla completa; el chat solo está en la burbuja flotante. |
| `GET` | `/api/chatbot/catalogo` | Público; suites, tarifas y disponibilidad desde la base. |
| `GET` | `/api/chatbot/estado` | Público; estado de cola, modo, uso y bandera de derivación. |
| `GET` | `/api/chatbot/historico` | Público; mensajes de la conversación actual. |
| `POST` | `/api/chatbot/mensaje` | Público o cliente; CSRF requerido; limitado por IP y por conversación. |
| `POST` | `/api/chatbot/reiniciar` | Público o cliente; CSRF requerido; limpia el estado de cola. |
| `GET` | `/empleado/recepcion`, `/empleado/checkout` | Requieren ADMIN/RECEPCION (el rack también admite LIMPIEZA/ROOMSERVICE); páginas reales de habitaciones y salidas. |
| `GET` | `/empleado/limpieza`, `/empleado/averias` | Requieren ADMIN/LIMPIEZA; tablero de turnaround y reporte de incidencias. |
| `GET` | `/empleado/roomservice` | Requiere ADMIN/ROOMSERVICE; comandas y panel de stock. |
| `GET` | `/empleado/api/habitaciones` | Estado del rack y foto de cada suite para recepción. |
| `GET` | `/empleado/api/habitaciones/{id}/ocupacion` | Ocupación por horas del detalle del rack (ADMIN/RECEPCION). El check-in se valida con QR en `/recepcion/reservas`, no desde el rack. |
| `GET/POST` | `/empleado/api/checkout` y `/checkout/{id}` | Salidas en curso y check-out manual con orden de limpieza. La página pide confirmación con el modal flotante rojo de `static/js/confirmar-flotante.js`. |
| `GET/POST` | `/empleado/api/limpieza`, `/limpieza/{id}/iniciar` y `/finalizar` | Órdenes abiertas y transiciones de limpieza. |
| `GET/POST` | `/empleado/api/averias`, `/{id}/atender` y `/{id}/resolver` | Alta y transiciones de averías, con sincronización del rack. |
| `GET/PATCH` | `/empleado/api/roomservice/stock` y `/{id}` | Consulta y ajuste de stock; ADMIN/ROOMSERVICE. |
| `GET` | `/api/empleado/novedades` | Feed unificado de reservas, comandas, checkout, limpieza y averías para el portal. |

En `/api/**`, los errores de autenticación/autorización tienen respuestas JSON. El chatbot no exige sesión: el anónimo se identifica con la cookie `ECLIPSE_CHAT_SID` y el cliente con su sesión HTTP. Los límites y la clasificación de intenciones están en `ChatbotServiceImpl`, `ChatbotRateLimiter` e `IntencionChatbotDetector`. `SecurityConfig` exige `ROLE_CLIENTE` además de la sesión para `/api/auth/client/perfil`, `/api/auth/client/reservas/**` y `/api/auth/client/cuenta`, de modo que un empleado autenticado recibe `403` y no puede leer el perfil de un cliente. En el portal, `/empleado/api/**` admite los cuatro roles; checkout exige ADMIN/RECEPCION, limpieza y averías exigen ADMIN/LIMPIEZA, y stock exige ADMIN/ROOMSERVICE. La página `/empleado/averias` está restringida a ADMIN/LIMPIEZA aunque la API de averías admita los cuatro roles. Que exista una regla no implica que haya una ruta o módulo implementado detrás.

`SecurityConfig` usa BCrypt con costo 10 y `HttpSessionSecurityContextRepository`. Las sesiones tienen 30 minutos de inactividad; la cookie es `HttpOnly` y `SameSite=Lax`. `Secure` es falso en desarrollo y se activa con el perfil `prod`. El ID de sesión cambia tras login/registro.

### Catálogo público

`CatalogoController` sirve dos vistas Thymeleaf (`catalogo/index` y `catalogo/detalle`) y tres rutas JSON. Las rutas están permitidas en ambas cadenas de `SecurityConfig`; reservar sigue exigiendo `ROLE_CLIENTE`, por lo que el botón de reserva redirige al login cuando no hay sesión.

`CatalogoServiceImpl` reutiliza `IReservaService` para no duplicar las reglas de reserva:

- `listarTiposHabitacion()`, `listarTarifas()` y `listarModalidades()` alimentan las tarjetas.
- Sin fecha/hora, la disponibilidad de la tarjeta cuenta habitaciones con `estado_rack` `LIBRE` o `DISPONIBLE`.
- Con fecha/hora y modalidad, delega en `listarHabitacionesDisponibles(...)`, que descarta cruces con reservas y extensiones activas.
- El precio "desde" es el menor de las tarifas vigentes; si no hay vigentes, usa todas las tarifas configuradas.
- Las amenidades se guardan en `tipo_habitacion.amenidades` como texto separado por `|`. La columna es nullable para que `ddl-auto=update` no falle sobre bases existentes.

`GET /api/catalogo/disponibilidad` es la versión pública de la consulta de disponibilidad y usa `DisponibilidadRateLimiter` (30 solicitudes por minuto e IP) para evitar abuso. La API no requiere CSRF porque solo expone lecturas GET.

En una base sin habitaciones, `DemoCatalogInitializer` carga las siete categorías públicas del hotel,
sus amenidades, imágenes locales, tarifas L-J (aplicadas todos los días por decisión de producto) y
los 39 números publicados. Si ya hay inventario, el inicializador no reasigna ni elimina habitaciones.
La suite técnica 101 que crea `RoomServiceDataInitializer` permanece disponible para probar room service,
pero se excluye del catálogo público, la reserva y las tarjetas del asistente.

### Registro de cliente

El wizard actual tiene dos pasos:

1. Datos personales: nombre, apellido, documento, país emisor, edad, teléfono y aceptación de privacidad.
2. Correo electrónico, confirmación de correo, contraseña y confirmación de contraseña.

El navegador valida en cada campo, consulta disponibilidad con debounce aproximado de 500 ms, habilita el botón de avance/creación según la validez y enfoca el primer error al enviar. La confirmación de correo y contraseña se compara en el navegador y no se manda en el JSON.

En el backend:

- El correo se normaliza a minúsculas, se limita a dominios configurados, se contrasta con una lista de dominios desechables y, durante el registro, se verifica que el dominio publique MX.
- DNI requiere 8 dígitos; CE/pasaporte aceptan 6–20 caracteres alfanuméricos.
- El teléfono se normaliza y valida como E.164.
- Correo, documento y teléfono tienen comprobación de unicidad y restricciones únicas declaradas en `Cliente`.
- La edad y aceptación de privacidad se validan; la fecha de aceptación se persiste.
- La contraseña de registro acepta 8–20 caracteres, rechaza la lista local de claves comunes y fragmentos de datos personales, y se almacena mediante BCrypt. La interfaz muestra un medidor de fortaleza, no una lista de recomendaciones.
- No hay envío de OTP ni verificación de titularidad de correo/teléfono implementados en el flujo actual.

Las consultas de disponibilidad usan GET, con el valor en la URL. El limitador es local a cada proceso: permite 30 consultas por minuto e IP; no es un control distribuido.

### Login de empleado y cliente

- Empleados: autenticación por `username`; el servicio rechaza cuentas inactivas y deriva roles/permisos desde `Empleado` y `RolEmpleado`.
- Clientes: autenticación por correo, con mensaje genérico `Credenciales inválidas`; no se exige verificación de correo.
- Cinco fallos para la misma IP e identidad activan un bloqueo de 3 minutos. El mapa de intentos y el rate limit viven en memoria y se limpian al expirar/reiniciar; no sustituyen un control distribuido.
- El registro de fallos escribe una referencia hash parcial y la cantidad, no el usuario, IP ni contraseña en texto plano.

### Asistente: modos, límites y recomendación de suites

- **Modo público**: visitante sin sesión. 10 mensajes por minuto por IP y 12 por conversación; solo responde intenciones del catálogo (saludo, tarifa, disponibilidad, servicios, política) y dirige al usuario a las suites libres con enlaces Ver al catálogo. Una consulta abierta devuelve una respuesta predefinida que invita a crear una cuenta.
- **Modo cliente**: sesión `ROLE_CLIENTE`. 30 mensajes por minuto y sin tope por conversación; puede hacer preguntas libres contra Gemini, que recomienda suites con enlaces Ver.
- **Cliente con respaldo**: si Gemini falla o no hay `GEMINI_API_KEY`, el cliente recibe la respuesta predefinida correspondiente a su intención y la conversación continúa.
- **Derivación a recepción (inactiva)**: el asistente ya no deriva ni activa `ColaDerivacionStore`; una petición de «hablar con recepción» se responde aquí con las suites recomendadas y sus enlaces Ver. El contrato JSON conserva `derivado`, `estadoCola` y `minutosRestantes`, pero quedan en `false`/`SIN_COLA`/`0`; `ColaDerivacionStore` sigue existiendo por si se retoma el flujo.
- Los contadores de límite viven en memoria de cada instancia; no son controles distribuidos.

## Persistencia y modelo de datos

El perfil predeterminado es `neon`: usa las variables de conexión del `.env` y `spring.jpa.hibernate.ddl-auto=none` para no alterar el esquema remoto. El perfil explícito `default` usa el PostgreSQL local (`siweb_eclipse`) y `ddl-auto=update`. El perfil `demo` usa H2 en memoria y `create-drop`; las pruebas también usan H2 y no necesitan acceso a Neon ni a la base PostgreSQL local.

Clases JPA con `@Entity` y sus tablas actuales:

| Entidad | Tabla | Área |
| --- | --- | --- |
| `Cliente` | `cliente` | Cuenta, documento, contacto y aceptación de privacidad. |
| `Empleado` | `empleado` | Cuenta de empleado, estado y rol. |
| `RolEmpleado` | `rol_empleado` | Rol y permisos del empleado. |
| `Habitacion` | `habitacion` | Habitación y estado de rack. |
| `TipoHabitacion` | `tipo_habitacion` | Clasificación de habitación. |
| `ModalidadTurno` | `modalidad_turno` | Modalidad/duración de estadía. |
| `TarifaHabitacion` | `tarifa_habitacion` | Precio por tipo y modalidad; usa `TarifaHabitacionPK`. |
| `ComprobantePago` | `comprobante_pago` | Comprobante y datos de cobro asociados por identificador. |
| `TransaccionPago` | `transaccion_pago` | Transacciones vinculadas al comprobante. |
| `ConversacionChatbot` | `conversacion_chatbot` | Conversación de chatbot, cliente opcional y marca de derivación. |
| `MensajeChatbot` | `mensaje_chatbot` | Mensajes de la conversación, con rol e intención. |
| `ReservaEstadia` | `reserva_estadia` | Reserva, QR, pago, check-in/check-out y vínculo con suite. |
| `ExtensionEstadia` | `extension_estadia` | Ampliaciones de estadía posteriores al check-in. |
| `OrdenLimpieza` | `orden_limpieza` | Orden generada por check-out y su avance. |
| `ReporteAveria` | `reporte_averia` | Incidencia por suite y estado de atención. |
| `CategoriaProducto` | `categoria_producto` | Categorías de la carta de room service. |
| `Producto` | `producto` | Productos, precio e inventario. |
| `PedidoRoomService` | `pedido_room_service` | Cabecera de comanda, estado y método de pago contraentrega (`metodoPago`). |
| `DetallePedidoRS` | `detalle_pedido_rs` | Ítems y precios congelados de la comanda. |
| `AgendaEvento` | `agenda_evento` | Eventos de la agenda del empleado. |
| `AgendaNotificacion` | `agenda_notificacion` | Avisos del módulo de agenda. |

`ConversacionChatbot` y `MensajeChatbot` son las entidades del chatbot con lectura/escritura activas: las usa `ChatbotServiceImpl` junto con `Habitacion`, `TipoHabitacion` y `TarifaHabitacion` para componer el catálogo. Las entidades de reservas, limpieza, averías y room service ya están persistidas y tienen servicios/controladores activos; `ExtensionTurno` sigue siendo un marcador vacío y no debe confundirse con `ExtensionEstadia`.

Relaciones JPA explícitas verificadas en el código: `Empleado` → `RolEmpleado`, `Habitacion` → `TipoHabitacion`, `TarifaHabitacion` → `TipoHabitacion` y `ModalidadTurno`, y `TransaccionPago` → `ComprobantePago`. Los datos de cliente imponen unicidad en correo, número de documento y teléfono.

`ReservaEstadia` conserva suite, habitación física, modalidad, intervalo, método de pago, estado, vencimiento de la retención, token QR y fechas de pago/check-in. Los estados incluyen `PENDIENTE_PAGO`, `CONFIRMADA`, `CHECKED_IN`, `CANCELADA` y `EXPIRADA`. La disponibilidad usa intervalos semiabiertos y excluye las reservas activas que se crucen con la habitación elegida; los holds pendientes solo bloquean mientras su vencimiento siga vigente. Un proceso periódico libera holds expirados. El checkout valida localmente la marca/longitud de la tarjeta y el vencimiento; el PAN, vencimiento, CVV y celular Yape se borran antes de enviar la solicitud. Si el cliente lo solicita, el navegador conserva hasta tres entradas con nombre del titular, marca y últimos cuatro dígitos para selección local, sin repetir una combinación de marca y últimos cuatro dígitos. Para Yape se envía solo el código de aprobación reportado de seis dígitos, aclarado como referencia y no PIN/OTP; se añade al aviso de recepción junto con cliente, método y monto. La reserva permanece pendiente para revisión y no representa un cobro aprobado. No existe aún integración con Mercado Pago ni cobro real.

En la carpeta `entity` ya están implementadas las entidades de reservas, limpieza, averías, productos y comandas. Quedan marcadores vacíos ajenos al flujo activo, como `ExtensionTurno`; no usar esos nombres como evidencia de tablas activas.

## Interfaz y movimiento visual

- `static/index.html`: portada pública `/`; hero, secciones de experiencia y la galería `#suite-gallery` que `landing-suites.js` rellena con suites reales. Los enlaces rotulados "Inicio" apuntan a `/` y los de suites a `/catalogo`.
- `templates/inicio.html`: página de suites temáticas (`/inicio`, con sesión); la cabecera muestra el nombre real del cliente con icono y enlaza a `/cliente/perfil`, y añade enlaces a `/` y a `/catalogo`.
- `templates/cliente/perfil.html`: perfil del cliente en dos columnas (panel principal + menú lateral con las cuatro secciones) con modal de boleta.
- `templates/asistente.html`: guía de uso de `/asistente` a pantalla completa, sin chat embebido.
- `templates/auth/login.html` y `registro.html`: formularios Thymeleaf.
- `static/css/home.css`: tema oscuro, paneles, responsive layout, fondo `/img/hotel-eclipse-background.png`, estados de validación y transiciones.
- `static/css/perfil-cliente.css`: variables del tema del hotel, layout de dos columnas, tarjetas de reserva, formulario y modal de boleta.
- `static/css/asistente.css`: estilos de la guía de uso de `/asistente`.
- `static/css/chatbot-widget.css` y `static/js/chatbot-widget.js`: cajón flotante inyectado en la portada, `/inicio` y la guía.
- `static/js/perfil-cliente.js`: navegación entre secciones, `PUT` de perfil con CSRF, borrado de cuenta y carga de la boleta.
- `static/js/landing-sesion.js`: en la portada, pide `GET /api/auth/client/perfil` y sustituye «Iniciar sesión» por el nombre del cliente con enlace al perfil en la cabecera y en el menú flotante.
- `static/js/landing-suites.js`: en la portada, pide `GET /api/catalogo` y pinta hasta seis tarjetas de suite con imagen, badge de disponibilidad, precio desde y enlace a `/catalogo/{codTipo}`; si la llamada falla muestra un enlace de respaldo al catálogo.
- `static/js/auth-login.js`: CSRF, login/registro, validación del wizard, disponibilidad, estados de carga y controles de mostrar contraseña.
- El panel y la marca aparecen con movimientos cortos; los pasos del wizard entran suavemente, y campos, botones y barra de progreso tienen transiciones.
- `prefers-reduced-motion: reduce` reduce a prácticamente cero las animaciones/transiciones y desactiva el desplazamiento suave.
- El botón de visibilidad de contraseña es compacto, con icono de ojo.

## Configuración y secretos

| Archivo/variable | Función |
| --- | --- |
| `application.properties` | Perfil Neon predeterminado, PostgreSQL local al activar `default`, Hibernate, sesión y listas permitidas/desechables de dominios. |
| `application-neon.properties` | Variables `NEON_DATASOURCE_*`; desactiva cambios automáticos del esquema. |
| `application-demo.properties` | H2 en memoria. |
| `application-prod.properties` | Activa `Secure` para la cookie de sesión. |
| `NEON_DATASOURCE_URL`, `NEON_DATASOURCE_USERNAME`, `NEON_DATASOURCE_PASSWORD` | Conexión del perfil Neon, definidas en `.env` o como variables de entorno. |
| `SPRING_DATASOURCE_PASSWORD` | Contraseña de PostgreSQL local al activar `SPRING_PROFILES_ACTIVE=default`. |
| `APP_AUTH_EMAIL_DOMINIOS_PERMITIDOS` | Dominios separados por coma; predeterminados: Gmail, Hotmail, Outlook y Yahoo. |
| `APP_AUTH_EMAIL_DOMINIOS_DESECHABLES` | Dominios desechables conocidos, separados por coma. |
| `APP_SEED_ADMIN_PASSWORD`, `APP_SEED_RECEPCION_PASSWORD`, `APP_SEED_ROOMSERVICE_PASSWORD` | Contraseñas semilla; el inicializador solo actúa con perfiles `demo`/`dev`/`default` y solo crea cuentas si las tres variables están presentes. |
| `GEMINI_API_KEY` | Clave de la API de Gemini. Vive en `.env` (raíz, ignorado por git) o en una variable de entorno; sin ella el asistente responde con respuestas predefinidas. |
| `app.chat.*` en `application.properties` | `base-url`, `api-key`, `modelo`, `timeout-ms`, `max-historial`, `max-entrada`, `limite-publico-min`, `limite-cliente-min`, `max-mensajes-anonimos`. |

No añadir secretos a archivos versionados. `application.properties` importa el `.env` de la raíz con `spring.config.import=optional:file:./.env[.properties]`, y `.env` está en `.gitignore`; una variable de entorno con el mismo nombre pisa al archivo. El secreto no entra al jar porque la importación usa `file:` y no `classpath:`. El perfil `prod` debe utilizar HTTPS para que la cookie `Secure` pueda viajar.

## Módulos activos y pendientes

El portal del empleado ya tiene flujo operativo: rack con detalle mensual de ocupación por horas (el check-in se valida con QR en la bandeja «Validar reservas», y el detalle del rack solo enlaza allí), check-out con orden de limpieza, tablero de limpieza, reporte de averías y stock de room service. La carta del huésped (`/menu-suite`) y el panel del empleado (`/empleado/roomservice`) usan templates distintos y comparten la API de comandas; la carta y la creación de pedidos se limitan a una estadía con check-in vigente o a un QR activo, y la página revalida el acceso mientras permanece abierta. Al crear un pedido el huésped elige obligatoriamente método de pago (`EFECTIVO`/`TARJETA`/`YAPE`) solo como indicación y recibe una boleta; el cobro es contraentrega manual fuera del sistema (el empleado cobra al entregar y solo avanza estados). `EmpleadoNotificacionesApiController` expone `GET /api/empleado/novedades` con el feed unificado de reservas, comandas, check-outs, limpiezas y averías; el enlace de check-in abre la habitación y resalta su reserva en el calendario, mientras el de check-out abre una vista rápida con acción solo si la salida sigue pendiente. Lo consume `static/js/empleado-notificaciones.js` en todas las pantallas del portal; cada aviso puede ocultarse con **×** tras confirmar en un modal flotante en rojo (`static/js/confirmar-flotante.js`, compartido con el check-out), guardando los ids en `sessionStorage` para no reacumularlos en el refresco. `GET /api/empleado/notificaciones` sigue perteneciendo a `AgendaEmpleadoController` y no debe mapearse dos veces.

Siguen pendientes o sin uso: `RackController` (reemplazado por `EmpleadoHabitacionesApiController`), `IFacturacionService`/`FacturacionServiceImpl`, `ExtensionTurnoRepository`/`ExtensionRequestDTO`/`ExtensionTurno`, los DTO `RackSuiteResponseDTO` y `LiquidacionResponseDTO`, `CacheConfig`, las utilidades vacías y algunos recursos estáticos/templates marcadores. No anunciar facturación/PDF como terminada sin implementar esos archivos.

## Validación técnica del estado documentado

- Suite Maven más reciente: 328 pruebas, 0 fallos y 0 errores en `.\mvnw.cmd test` (incluye checkout, limpieza, averías, stock, notificaciones, room service, reservas, chatbot y portal del empleado).
- Las pruebas de integración usan H2 en memoria.
- El objetivo configurado en `pom.xml` es Java 21; no se ha cambiado aquí a Java 25.
- Comando de pruebas en Windows: `.\mvnw.cmd test`.

