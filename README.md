# Siweb Eclipse

Aplicación web para la gestión de un hotel. El proyecto usa Spring Boot y está organizado como un monolito por capas: interfaz web, controladores, servicios, repositorios y entidades JPA.

## Estado actual

### Implementado

- Portada de Hotel Eclipse y página 404 personalizadas.
- Login de empleados con usuario y contraseña, con roles y permisos cargados desde la base de datos.
- Registro de clientes en dos pasos: datos personales y credenciales; al terminar se inicia la sesión sin depender de códigos por correo o SMS.
- Aceptación de privacidad registrada con fecha al crear la cuenta.
- Login de clientes por correo y contraseña.
- Contraseñas de clientes y empleados almacenadas con BCrypt; nunca se guarda la contraseña en texto plano.
- Sesiones HTTP para los accesos de cliente y empleado.
- Catálogo de siete suites y flujo de reserva por habitación física, con disponibilidad por intervalo, duración de 4, 6 o 12 horas y vista previa.
- Catálogo público `/catalogo` con disponibilidad operativa y por fecha/hora, filtros por texto, disponibilidad, duración y orden, ficha de detalle por suite, amenidades y API JSON reutilizable.
- La reserva se confirma de inmediato por defecto mientras no haya pasarela integrada (`app.reserva.pago-directo=true`), sin retención ni pantalla de cobro. Con `APP_RESERVA_PAGO_DIRECTO=false`, se retiene la habitación cinco minutos y queda pendiente de validación manual en recepción.
- En el flujo de validación manual, el formulario valida localmente formato y longitud de tarjeta según la marca y vencimiento `MM/AA`; permite guardar hasta tres tarjetas en el navegador con titular, marca y últimos cuatro dígitos, sin almacenar el número completo, vencimiento ni CVV. Yape solicita celular peruano y código de aprobación de seis dígitos (no PIN/OTP). No hay integración con pasarela ni se realiza un cobro; datos completos de tarjeta y celular no se envían al servidor. Recepción revisa el método, monto y referencia Yape reportada antes de confirmar. El pago en efectivo se completa en recepción.
- Código QR desde el alta de la reserva para presentarlo a recepción; después del check-in, el cliente puede pedir tiempo extra con las modalidades configuradas o una duración personalizada de 1 a 72 horas. El reporte de pago queda pendiente de validación manual por recepción y aparece en su bandeja/notificaciones.
- Tablero de novedades del portal del empleado: reservas, comandas, check-outs, limpiezas y averías en un solo panel, con conteos, refresco automático, botón «Ver» que abre el detalle y **×** para ocultar un aviso ya atendido (modal flotante en rojo con confirmación, sin acumular). Las confirmaciones del portal (notificaciones y check-out) usan `static/js/confirmar-flotante.js` en lugar del `confirm` nativo.
- Catálogo de las siete categorías publicadas por Hotel Eclipse, con imágenes locales, tarifas
  basadas en los precios L-J del sitio y los 39 números de habitación. Las duraciones 4/6/12 horas
  conservan una tarifa uniforme todos los días.
- Bloqueo temporal de 3 minutos a partir del quinto fallo para la combinación de IP y usuario/correo.
- Validación de datos, normalización de correos, rechazo de correo/documento duplicados y respuestas JSON de error.
- Interfaz de autenticación adaptable a móvil, con fondo del hotel, wizard de registro, transiciones y animaciones breves; respeta `prefers-reduced-motion`.
- Esquema Neon protegido con `ddl-auto=none`; Hibernate actualiza el esquema solo al activar el perfil local `default`.
- Pruebas unitarias, MVC y de integración con H2 en memoria para registro, autenticación, validaciones y sesión.
- Asistente **Eclipse Suites** disponible en la burbuja flotante de casi todas las páginas; `/asistente` es la guía de uso a pantalla completa (sin chat embebido).
- Widget flotante de chat disponible en la portada y en `/inicio` para cualquier visitante.
- Respuestas públicas sin cuenta para saludo, tarifas, disponibilidad, servicios y política de estadía; el resto de preguntas invita a crear una cuenta.
- Preguntas libres de clientes logueados contra la API de Gemini (`GEMINI_API_KEY`), con respaldo automático a respuestas predefinidas si el servicio falla.
- Límites de uso: 10 mensajes/minuto por IP y 12 por conversación anónima; 30/minuto para clientes.
- Derivación a recepción registrada en la conversación con cola de espera estimada de 2 minutos.
- Perfil de usuario del cliente en `/cliente/perfil` con cuatro secciones: consultar información, historial de reservas, configurar datos y eliminar cuenta.
- Cabecera de `/inicio` y de la portada con el nombre real del cliente y enlace a su perfil; los empleados ven el enlace a `/empleado/perfil`.
- Tras iniciar sesión, el cliente aterriza en la portada `/` (no en la página de suites); el empleado cae en `/empleado`. Todos los enlaces rotulados "Inicio" o "Volver al inicio" apuntan a `/`, y los rotulados "suites", "Nueva reserva" o "Explorar suites" apuntan a `/catalogo`.
- Galería de suites en vivo en la portada: `js/landing-suites.js` pide `GET /api/catalogo` y pinta hasta seis tarjetas con imagen real, disponibilidad y precio desde, más un CTA hacia `/catalogo/{codTipo}`.
- Edición de nombre, apellido, teléfono en formato internacional E.164 y edad desde el perfil, con validación en servidor.
- Eliminación de cuenta: desactiva la cuenta (no borra las reservas), cierra la sesión y libera correo, documento y teléfono para volver a registrarse con el mismo correo.
- Boleta en pantalla con número `001-00000NN`, subtotal, IGV 18 % y total; la emisión de PDF y el envío por correo siguen fuera de la demo.

### Pendiente o limitado

- Recuperación de contraseña y controles independientes contra abuso distribuido (los límites actuales viven en memoria).
- Paneles de trabajo distintos por rol: el portal comparte sidebar y permisos, pero todavía no hay un dashboard propio por rol.
- Completar facturación/PDF y los reportes que aún no están conectados. Los paneles de rack, check-out, limpieza, averías y stock ya están activos; `ReporteExcelController`, `RoomServiceController` y sus pruebas están en verde.
- El seed oficial se aplica únicamente cuando no hay habitaciones registradas. En bases existentes
  se conserva el inventario y sus asociaciones para proteger reservas e historial; la suite técnica
  101 de room service se excluye del catálogo público y de las tarjetas del asistente.
- Validar la actualización del esquema sobre una copia de la base PostgreSQL usada por el equipo. Las pruebas automáticas usan H2 y no modifican esa base.
- Cambiar o eliminar las credenciales de empleados de prueba antes de desplegar.
- La derivación a recepción quedó inactiva: el asistente responde aquí con suites recomendadas y botones Ver. Si se retoma, hay que reconectar `ColaDerivacionStore` a una pantalla de recepción.
- Mover los límites del asistente a almacenamiento compartido antes de desplegar más de una instancia.

## Tecnologías

- Java 21+
- Spring Boot 4
- Spring MVC y Thymeleaf
- Spring Security
- Spring Data JPA / Hibernate
- Neon PostgreSQL para la ejecución normal; `.env` proporciona la conexión
- PostgreSQL local al activar explícitamente el perfil `default`
- H2 en memoria para el perfil `demo` y para pruebas
- HTML, CSS y JavaScript sin framework para las vistas de autenticación
- Maven Wrapper

## Arquitectura

La aplicación es un monolito Spring Boot/MVC. La descripción de módulos, rutas, seguridad, persistencia y estado de implementación está en [ARCHITECTURE.md](./ARCHITECTURE.md).

```mermaid
flowchart LR
    U[Usuario] --> UI[Thymeleaf y recursos estáticos]
    UI -->|GET de páginas| MVC[Controladores MVC]
    UI -->|fetch JSON y CSRF| API[API /api/auth y /api/chatbot]
    MVC --> SEC[Spring Security y sesión HTTP]
    API --> SEC
    API --> S[Servicios de autenticación y chatbot]
    S -->|sin clave o fallo| P[Respuestas predefinidas]
    S -->|cliente logueado| G[Gemini API]
    S --> R[Repositorios Spring Data JPA]
    R --> J[Hibernate / JPA]
    J --> DB[(PostgreSQL)]
    T[Pruebas] --> H2[(H2 en memoria)]
```

### Responsabilidades por capa

- `controller`: recibe solicitudes REST y de páginas; las rutas activas son portada/inicio, autenticación y asistente.
- `service`: valida y ejecuta reglas de registro, política de correo, autenticación y bloqueo de intentos; `service/impl` contiene la orquestación del chatbot y `service/gemini` el cliente HTTP de Gemini.
- `dao`: repositorios Spring Data JPA para consultar y persistir entidades.
- `entity`: modelo relacional persistido, incluyendo `Cliente`, `Empleado`, `Habitacion`, `ConversacionChatbot` y `MensajeChatbot`.
- `dto`: contratos de entrada/salida de la API; evita exponer directamente las entidades.
- `config`: seguridad, codificador BCrypt, configuración del chatbot, semillas de suites de desarrollo e inicialización de empleados.
- `resources/static`: portada, imagen de fondo, estilos y JavaScript que consume la API; el asistente usa `chatbot-widget.*` (burbuja) y `asistente.css` solo para la guía de `/asistente`.
- `resources/templates`: páginas Thymeleaf de login, registro, error, asistente y vistas de los módulos.

La cadena API mantiene CSRF activo también para los endpoints públicos de login y registro; el JavaScript solicita el token antes de enviar operaciones POST.

## Rutas implementadas

| Método | Ruta | Uso |
| --- | --- | --- |
| `GET` | `/` | Portada pública; incluye la galería de suites en vivo y el CTA de reserva. |
| `GET` | `/login` (o `?tipo=cliente`) | Formulario de login de huésped/cliente; es el default del navbar. |
| `GET` | `/login?tipo=empleado` | Formulario de login de empleado. |
| `GET` | `/registro` | Formulario de registro de cliente. |
| `GET` | `/inicio` | Página de suites temáticas con sesión; redirige al login si no hay sesión autenticada. |
| `GET` | `/catalogo` | Catálogo público con filtros `q`, `fecha`, `hora`, `modalidadId`, `soloDisponibles` y `orden`. |
| `GET` | `/catalogo/{codTipo}` | Ficha pública de una suite con amenidades, tarifas y habitaciones. |
| `GET` | `/api/catalogo` | API JSON pública con los mismos filtros del catálogo. |
| `GET` | `/api/catalogo/{codTipo}` | Detalle JSON de una suite. |
| `GET` | `/api/catalogo/disponibilidad?tipoHabitacionId=...&fecha=...&hora=...` | Disponibilidad pública por intervalo; acepta `modalidadId` y limita consultas por IP. |
| `GET` | `/cliente/reservas/nueva?tipoId={id}` | Requiere rol `CLIENTE`; permite elegir habitación física, fecha, hora y duración. |
| `GET` | `/cliente/reservas/disponibilidad` | Devuelve habitaciones libres para el intervalo; excluye las bloqueadas por limpieza o avería abierta. |
| `POST` | `/cliente/reservas` | Con `app.reserva.pago-directo=true` (por defecto) crea la reserva `CONFIRMADA` con QR, sin retención ni pantalla de pago. Con `false`, retiene la habitación cinco minutos y la deja `PENDIENTE_PAGO`. |
| `GET` | `/cliente/reservas/{id}/pago` | Muestra el método de pago y la cuenta regresiva de la retención (solo si la reserva sigue pendiente). |
| `POST` | `/cliente/reservas/{id}/pagar` | Registra el método, envía un aviso a recepción y redirige al detalle de la reserva; no confirma el pago. La pantalla consulta el estado y muestra el QR cuando recepción valida el pago. Los datos de tarjeta, nombre, CVV y celular no se envían. Para Yape se incluye únicamente la referencia de aprobación reportada, de seis dígitos; no debe ser un PIN/OTP. |
| `GET` | `/cliente/reservas/{id}/qr` | Entrega el QR privado de una reserva confirmada. |
| `GET` | `/cliente/reservas` | Lista las reservas del cliente autenticado. |
| `GET` | `/cliente/reservas/{id}` | Muestra el estado, habitación, horario y QR de una reserva propia. |
| `GET` | `/cliente/reservas/{id}/extensiones/disponibilidad` | Consulta en vivo si el intervalo seleccionado sigue libre y devuelve su precio estimado. |
| `GET/POST` | `/cliente/reservas/{id}/extensiones/**` | Permite al huésped solicitar tiempo extra después del check-in; reporta tarjeta, Yape o efectivo para validación manual de recepción. Las horas personalizadas (1–72) se cotizan proporcionalmente a la tarifa vigente de 4 horas. |
| `POST` | `/cliente/reservas/{id}/cancelar` | Cancela una reserva propia aún pendiente de pago. |
| `GET` | `/recepcion/reservas` | Bandeja dentro del portal del empleado (sidebar) para validar pagos y check-in con cámara/QR sin salir del panel. |
| `POST` | `/recepcion/reservas/check-in` | Valida el token QR y registra el check-in. Con `Accept: application/json` responde JSON `{ok,mensaje}` para la bandeja AJAX; sin ese header conserva el redirect clásico. |
| `POST` | `/recepcion/reservas/{id}/confirmar` | En modo normal, confirma una solicitud después de revisar el pago; soporta JSON AJAX igual que el check-in. |
| `POST` | `/recepcion/reservas/{id}/cancelar` | Cancela una solicitud desde recepción; soporta JSON AJAX igual que el check-in. |
| `GET` | `/api/auth/csrf` | Emite el token CSRF que se usa en las solicitudes POST de la API. |
| `GET` | `/api/auth/client/disponibilidad?campo=...&valor=...` | Verifica disponibilidad de correo, documento o teléfono; limitado por IP. |
| `POST` | `/api/auth/client/dni/lookup` | Autocompleta nombres al completar un DNI válido; solo DNI emitidos en Perú y token CSRF. |
| `POST` | `/api/auth/login` | Login de empleado; recibe `username` y `password`. |
| `GET` | `/api/auth/me` | Datos del empleado autenticado. |
| `POST` | `/api/auth/client/register` | Crea la cuenta de cliente e inicia su sesión. |
| `POST` | `/api/auth/client/login` | Login de cliente; recibe `correoElectronico` y `password`. |
| `GET` | `/api/auth/client/me` | Datos del cliente autenticado. |
| `GET` | `/cliente/perfil` | Requiere rol `CLIENTE`; página de perfil con información, historial, edición y borrado de cuenta. |
| `GET` | `/api/auth/client/perfil` | Requiere rol `CLIENTE`; datos del cliente, su reserva activa y el total de reservas. |
| `PUT` | `/api/auth/client/perfil` | Requiere rol `CLIENTE` y `X-XSRF-TOKEN`; actualiza nombre, apellido, teléfono y edad. |
| `GET` | `/api/auth/client/reservas` | Requiere rol `CLIENTE`; historial de reservas en JSON. |
| `GET` | `/api/auth/client/reservas/{id}/boleta` | Requiere rol `CLIENTE`; boleta con subtotal, IGV y total de una reserva propia. |
| `DELETE` | `/api/auth/client/cuenta` | Requiere rol `CLIENTE` y `X-XSRF-TOKEN`; desactiva la cuenta y cierra la sesión. |
| `POST` | `/api/auth/logout` | Cierra la sesión API actual (filtro de logout de Spring Security). |
| `POST` | `/logout` | Cierra sesión mediante la cadena web de Spring Security y redirige a la portada `/` (no al login de cliente). |
| `GET` | `/menu-suite?token=...` | Página de room service; la carta solo se muestra durante un check-in vigente del cliente o con un QR activo. Barra superior estilo C-09: Inicio, Reserva, Servicio y Ayuda. |
| `GET` | `/empleado/roomservice` | Panel del empleado (rol `ROOMSERVICE` o `ADMIN`) con las comandas reales: métricas, tabla, filtro y avance de estado. |
| `GET` | `/api/roomservice/menu?token=...` | Carta JSON con categorías y productos solo para la suite autorizada por check-in vigente o QR activo. En clientes autenticados, `suitesDisponibles` solo contiene su habitación. Acepta `q` e `idCategoria`; sin acceso responde `403`. |
| `GET` | `/api/roomservice/acceso?token=...` | Revalida el acceso durante la visita a la carta; sin check-in vigente o QR activo responde `403`. |
| `POST` | `/api/roomservice/pedidos` | Crea una comanda solo para la suite autorizada del huésped; ignora la selección arbitraria y rechaza con `403` los pedidos sin estadía activa o QR vigente. Exige `metodoPago` (`EFECTIVO`, `TARJETA` o `YAPE`) solo como indicación de pago contraentrega (sin cobro en línea). Congela precios, descuenta stock y devuelve el código. |
| `GET` | `/api/roomservice/pedidos` | Listado de comandas para el panel del empleado; requiere rol `ROOMSERVICE` o `ADMIN`. |
| `GET` | `/api/roomservice/pedidos/{codigo}?token=...` | Estado de la comanda del huésped con avance automático; sin token se consulta solo por código. |
| `PATCH` | `/api/roomservice/pedidos/{codigo}/estado` | Fuerza el estado desde el sistema de empleado (rol ROOMSERVICE o ADMIN); solo permite avances. |
| `GET` | `/cliente/reservas/{id}/estado` | Devuelve el estado actualizado y si el QR está disponible para una reserva propia; la pantalla de confirmación lo consulta para reflejar la aprobación de recepción y el check-in. |
| `GET` | `/empleado/recepcion` | Rack visual con suites, métricas y detalle de ocupación; roles ADMIN y RECEPCION. |
| `GET` | `/empleado/checkout` | Salidas de recepción (ADMIN/RECEPCION), check-out manual y creación de la orden de limpieza. Acepta `?reserva=` para resaltar una estadía. La confirmación de la salida usa un modal flotante en rojo (`confirmar-flotante.js`), no el `confirm` del navegador. |
| `GET` | `/empleado/limpieza` | Tablero de turnaround (ADMIN/LIMPIEZA): órdenes pendientes/en curso, iniciar y finalizar limpieza. Acepta `?orden=` para resaltar una orden. |
| `GET` | `/empleado/averias` | Reporte de incidencias (ADMIN/LIMPIEZA): crear, atender y resolver averías. Acepta `?inc=` para resaltar una incidencia. |
| `GET` | `/empleado/api/habitaciones` | Suites con estado de rack y la foto `imagen` de la suite (foto genérica `/img/habitaciones/suite-basica.webp` si no hay galería) para recepción. |
| `GET` | `/empleado/api/habitaciones/{id}/ocupacion?anio=&mes=` | Reservas de una habitación con sus horas exactas para el detalle mensual del rack. El check-in no se registra desde el rack: el detalle enlaza a `/recepcion/reservas` para validar el QR. |
| `GET` | `/empleado/api/checkout` | Resumen y lista de estadías en curso listas para salida. |
| `POST` | `/empleado/api/checkout/{id}` | Procesa la salida: deja la reserva `CHECKED_OUT`, bloquea la suite para limpieza (o avería activa) y crea la orden. |
| `GET` | `/empleado/api/limpieza` | Resumen y órdenes de limpieza abiertas. |
| `POST` | `/empleado/api/limpieza/{id}/iniciar` y `/finalizar` | Transiciones de la orden; al finalizar libera la suite si no hay otras incidencias. |
| `GET/POST` | `/empleado/api/averias` | Resumen/lista y alta de incidencias por suite. |
| `POST` | `/empleado/api/averias/{id}/atender` y `/resolver` | Cambian el estado de la avería y sincronizan el rack. |
| `GET` | `/empleado/api/roomservice/stock` | Stock de la carta con categoría, precio y marcas `stockBajo`/`agotado`; roles ROOMSERVICE/ADMIN. |
| `PATCH` | `/empleado/api/roomservice/stock/{id}` | Ajusta `stockDisponible` (entero ≥ 0); roles ROOMSERVICE/ADMIN. |
| `GET` | `/api/empleado/novedades` | Tablero del empleado (roles ADMIN, RECEPCION, LIMPIEZA y ROOMSERVICE): `{resumen, notificaciones}` con reservas, comandas, check-outs, limpiezas y averías. El panel se consulta cada 20 s. |
| `GET` | `/asistente` | Página pública de guía de uso a pantalla completa; el chat solo vive en la burbuja flotante. |
| `GET` | `/api/chatbot/catalogo` | Suites, tarifas y disponibilidad tomadas de la base de datos. |
| `GET` | `/api/chatbot/estado` | Estado de cola, modo, uso de mensajes y bandera de derivación. |
| `GET` | `/api/chatbot/historico` | Mensajes de la conversación actual. |
| `POST` | `/api/chatbot/mensaje` | Envía un mensaje al asistente; requiere `X-XSRF-TOKEN`. |
| `POST` | `/api/chatbot/reiniciar` | Limpia el estado de cola de la conversación. |

El registro de cliente recibe `tipoDocumento`, `numDocumento`, `paisEmisionDoc`, `correoElectronico`, `nombre`, `apellido`, `telefono`, `edad` y `password`. El formulario pide repetir el correo y la contraseña; compara ambos valores en el navegador y no envía los campos de confirmación al servidor.

Las rutas API usan sesión HTTP y responden JSON. CSRF también está activo para la API; la interfaz obtiene el token con `GET /api/auth/csrf` y lo envía como `X-XSRF-TOKEN`. Las contraseñas se almacenan con BCrypt. Los clientes tienen autoridad `ROLE_CLIENTE`; los empleados reciben sus roles y permisos desde la base.

Las habitaciones bloqueadas por limpieza o con averías abiertas no se ofrecen para reservas, check-in ni extensiones. Si coinciden ambas tareas, el bloqueo continúa hasta que las dos estén resueltas.

El room service solo está disponible para un cliente con reserva `CHECKED_IN`, check-out pendiente y estadía no vencida, o mediante el QR vigente ligado a la habitación; el acceso por QR es válido hasta su expiración en check-out. La carta limita `suitesDisponibles` a la única habitación autorizada y el servidor vuelve a validar el acceso al crear pedidos, por lo que no se puede elegir otra suite enviando un número manipulado. La página consulta `GET /api/roomservice/acceso` periódicamente y oculta la carta cuando el check-in deja de ser vigente. Con token, `GET /api/roomservice/pedidos/{codigo}` solo devuelve los pedidos de la suite dueña (`404` en caso contrario). La comanda guarda el precio congelado al momento del pedido y descuenta el stock de forma atómica (si otra comanda se adelantó, revierte con `409 Stock insuficiente`). Al crear el pedido el huésped debe elegir método de pago (`EFECTIVO`, `TARJETA` o `YAPE`) y recibe una boleta con el total y la leyenda de pago contraentrega; no hay pago online: el empleado cobra en persona al entregar y solo marca `ENTREGADO`. El estado `RECIBIDO → EN_PREPARACION → CONTROLADO → ENTREGADO` avanza solo con el tiempo según `app.roomservice.estados.minutos-*` en `application.properties`; el `PATCH` autenticado solo permite avanzar, nunca retroceder. El panel del empleado (`/empleado/roomservice`, template propio `roomservice/comandas.html`) consulta `GET /api/roomservice/pedidos`, muestra el método de pago en la columna «Pago» y avanza estados con el mismo `PATCH`.

> **Neon (ddl-auto=none):** antes de usar este flujo en la base existente hay que agregar la columna `metodo_pago` a `pedido_room_service`, por ejemplo `ALTER TABLE pedido_room_service ADD COLUMN metodo_pago varchar(20);` (y rellenar o hacer nullable las filas antiguas según convenga). En perfiles `demo`/`default` local el esquema se regenera solo.

La reserva y el room service están unidos: recepción valida el QR en `/recepcion/reservas/check-in` (la bandeja «Validar reservas»; el detalle del rack solo enlaza allí); ese check-in deja la suite en `OCUPADA` y liga `token_qr_dinamico` de la habitación al token de la reserva. El detalle de la reserva del huésped consulta el estado y muestra **Pedir room service** tras el check-in; el enlace lleva el token para preseleccionar su suite. Cancelar una reserva pendiente devuelve la suite a `LIBRE`. En el perfil `demo` la suite 101 se siembra con el token `demo-suite-101`, por lo que puedes abrir `http://localhost:8080/menu-suite` (o con `?token=demo-suite-101`) para recorrer el flujo completo. La carta usa fotos de stock de Pexels guardadas como URL directa en `producto.imagen`, sin archivos locales.

El portal del empleado comparte el tablero de novedades en todas las pantallas: `static/js/empleado-notificaciones.js` consulta `GET /api/empleado/novedades`, que mezcla reservas, comandas, check-outs, limpiezas y averías, las ordena por fecha y resume reservas pendientes/confirmadas/en curso, comandas activas, limpiezas activas y averías abiertas. Cada aviso incluye `id`, `tipo` (`RESERVA`, `CHECK_IN`, `CHECKOUT`, `COMANDA`, `LIMPIEZA` o `AVERIA`), `titulo`, `detalle`, `estado`, `fecha` y `enlace`. El botón «Ver» de check-in abre el detalle de la habitación y enfoca la reserva en el calendario; el de check-out abre la vista rápida con la opción de procesar la salida si sigue pendiente o el detalle histórico si ya se procesó. Los demás deep-links (`?comanda=`, `?orden=`, `?inc=`) conservan sus destinos. Cada aviso tiene una **×** que abre un modal flotante en rojo («¿Ya ejecutaste este aviso?») y lo oculta en `sessionStorage` para no reaparecer en el refresco de 20 s ni acumular la lista; el tope es de 80 ids. El bloque se actualiza solo cada 20 segundos. `GET /api/empleado/notificaciones` sigue siendo el feed del módulo de agenda y no cambió de formato.

### Asistente Eclipse

Abre `/asistente` sin iniciar sesión: es la **guía de uso** a pantalla completa (cómo reservar, cómo hablar con el asistente, servicios y accesos rápidos). El chat no está embebido en esa página; el asistente se usa desde la **burbuja flotante** presente en la portada, `/inicio`, el catálogo y las páginas del cliente.

Flujo de un mensaje:

1. El navegador pide `GET /api/chatbot/estado` y `GET /api/chatbot/catalogo`.
2. Envía `POST /api/chatbot/mensaje` con `{"mensaje": "..."}` y el encabezado `X-XSRF-TOKEN`.
3. El servidor clasifica la intención y responde con `respuesta`, `intencion`, `estadoCola`, `derivado`, `sugerencias`, `modo`, `mensajesUsados` y `mensajesMaximos`. `respuesta` puede incluir enlaces `[Ver …](/catalogo/{codTipo})` que la UI pinta como botón Ver hacia el detalle de la suite.
4. Sin sesión, la conversación se identifica con la cookie `ECLIPSE_CHAT_SID` (`HttpOnly`, `SameSite=Lax`, 30 días).

Los tres modos posibles de `modo`:

| Valor | Significado |
| --- | --- |
| `PUBLICO` | Visitante sin cuenta; solo intenciones del catálogo y máximo 12 mensajes por conversación. |
| `CLIENTE` | Cliente logueado; preguntas libres contra Gemini, sin tope por conversación. |
| `CLIENTE_FALLBACK` | Cliente logueado sin API key o con Gemini caído; recibe la respuesta predefinida de su intención. |

`estadoCola` queda siempre en `SIN_COLA` y `derivado` en `false`: el asistente ya no activa la derivación. Las peticiones de «hablar con recepción» se responden con las suites libres y sus botones Ver; `minutosRestantes` se mantiene en el contrato por compatibilidad.

### Flujo de uso

1. Arranca la aplicación con el perfil `demo` o con PostgreSQL.
2. Abre `http://localhost:8080`; no abras el HTML estático directamente desde el explorador de archivos.
3. Para un cliente nuevo, elige **Crear una cuenta** o abre `/registro`.
4. Completa los dos pasos del registro. La cuenta se crea y la sesión se inicia al enviar el formulario.
5. Para una cuenta de cliente existente, abre `/login?tipo=cliente` y usa el correo y la contraseña elegidos al registrarse.
6. Para empleados, abre `/login?tipo=empleado` y usa username y contraseña de desarrollo o las credenciales de la base configurada.
7. El cliente elige una suite, una habitación libre, la fecha, la hora y una duración de 4, 6 o 12 horas.
8. Por defecto, la reserva queda confirmada al instante y el QR aparece en el detalle. Si `APP_RESERVA_PAGO_DIRECTO=false`, la habitación se retiene cinco minutos y se muestra el checkout para reportar el pago; recepción lo valida manualmente en `/recepcion/reservas`. No se realizan cobros ni se envían datos completos de tarjeta, nombre, CVV o celular.
9. Al llegar, el cliente presenta el QR de la reserva y recepción lo valida en la bandeja «Validar reservas» (`/recepcion/reservas`); desde el detalle de la habitación en `/empleado/recepcion` solo hay un enlace a esa bandeja, sin check-in directo. La suite pasa a `OCUPADA`; la página del cliente se actualiza y habilita **Pedir room service** con su suite ya seleccionada. En demo también puede solicitar tiempo extra.
10. La emisión de boletas PDF y el envío por correo quedan fuera de esta demo.

### Contratos JSON

Registro de cliente, `POST /api/auth/client/register`:

```json
{
  "tipoDocumento": "DNI",
  "numDocumento": "12345678",
  "paisEmisionDoc": "PER",
  "correoElectronico": "cliente@example.com",
  "nombre": "Ana",
  "apellido": "Rojas",
  "telefono": "+51 999123456",
  "edad": 28,
  "password": "UnaClaveSegura123"
}
```

Login de cliente, `POST /api/auth/client/login`:

```json
{
  "correoElectronico": "cliente@example.com",
  "password": "UnaClaveSegura123"
}
```

Login de empleado, `POST /api/auth/login`:

```json
{
  "username": "<usuario configurado>",
  "password": "<contraseña ingresada por el usuario>"
}
```

Crear pedido de room service, `POST /api/roomservice/pedidos` (requiere check-in vigente o QR activo; la suite de entrega se valida en el servidor):
Actualizar perfil, `PUT /api/auth/client/perfil` (cabecera `X-XSRF-TOKEN`):

```json
{
  "nombre": "Ana María",
  "apellido": "Rojas Quispe",
  "telefono": "+51999123456",
  "edad": 31
}
```

La respuesta es el mismo objeto que `GET /api/auth/client/perfil`: `id`, `nombre`, `apellido`, `nombreCompleto`, `correoElectronico`, `tipoDocumento`, `numDocumento`, `paisEmisionDoc`, `telefono`, `edad`, `rol`, `fechaRegistro`, `activo`, `reservaActiva` y `totalReservas`. `reservaActiva` es `null` cuando no hay ninguna reserva vigente.

Boleta, `GET /api/auth/client/reservas/{id}/boleta`:

```json
{
  "idReserva": 17,
  "numeroBoleta": "001-0000017",
  "hotel": "ECLIPSE SUITES HOTEL",
  "cliente": "Ana Rojas",
  "tipoDocumento": "DNI",
  "numDocumento": "12345678",
  "correoElectronico": "cliente@example.com",
  "suite": "Suite Galaxia",
  "habitacion": "509",
  "modalidad": "4 horas",
  "fechaInicio": "15/06/2099 18:00",
  "fechaFin": "15/06/2099 22:00",
  "estado": "Confirmada",
  "metodoPago": "Yape",
  "cantidadPersonas": 2,
  "subtotal": 100.00,
  "igv": 18.00,
  "total": 118.00,
  "fechaEmision": "10/06/2099 09:30"
}
```

`DELETE /api/auth/client/cuenta` responde `{"mensaje": "Tu cuenta fue eliminada correctamente"}`. Después de la baja, el login devuelve `400` con «Tu cuenta fue eliminada. Puedes crear una nueva con el mismo correo», `GET /api/auth/client/disponibilidad?campo=correo` vuelve a marcar el correo como disponible y el registro reactiva la misma cuenta conservando sus reservas.

Crear pedido de room service, `POST /api/roomservice/pedidos`:

```json
{
  "numHabitacion": "101",
  "metodoPago": "YAPE",
  "items": [
    { "idProducto": 4, "cantidad": 2 }
  ]
}
```

`metodoPago` es obligatorio y admite solo `EFECTIVO`, `TARJETA` o `YAPE`: indica cómo pagará el huésped **al recibir el pedido** (contraentrega). No se procesa ningún cobro en línea; la boleta del pedido muestra el método elegido y el total. La respuesta (`201`) incluye `codigo` (formato `A1488`), `estado`, `estadoEtiqueta`, `metodoPago`, `metodoPagoEtiqueta`, `montoTotal`, `numHabitacion` e `items` con `nombre`, `cantidad` y `subtotal`. El mismo cuerpo sirve para consultar el seguimiento en `GET /api/roomservice/pedidos/{codigo}`. El panel del empleado muestra la columna «Pago» con el método y la marca «contraentrega»; el empleado cobra en persona al entregar y solo registra el avance de estado con el `PATCH` habitual.

Los logins y el registro devuelven datos básicos del usuario y guardan la autenticación en la sesión HTTP. En JavaScript las solicitudes usan `credentials: same-origin`, por lo que el navegador conserva la cookie de sesión. No se devuelve el hash de contraseña.

La lista de países del formulario envía un código ISO de tres letras (`PER`, `CHL`, `USA`, etc.). El prefijo telefónico se combina con el número antes de enviarlo, por ejemplo `+51 999123456`, y se guarda en el campo `telefono` existente.

El formulario requiere la aceptación expresa del tratamiento de datos; el servidor guarda esa aceptación y su marca de tiempo. La política explica el uso de los datos para administrar la cuenta y gestionar servicios de hospedaje. El registro no comprueba la titularidad del correo ni del teléfono; los códigos de verificación no forman parte del flujo.

## Requisitos

- JDK 21 o superior.
- Git.

Neon es el perfil predeterminado al ejecutar la aplicación sin especificar perfil; requiere las variables de conexión Neon en `.env`. Para probar el login sin PostgreSQL basta con JDK y Maven Wrapper; usa el perfil `demo` descrito abajo.

No hace falta instalar Maven globalmente: el repositorio incluye `mvnw` y `mvnw.cmd`.

### Estado de Java y compilación

El proyecto todavía tiene Java 21 como versión objetivo en `pom.xml`; no se ha aplicado la actualización del runtime a Java 25. La compilación se verificó correctamente con Java 24 usando Maven Wrapper:

```powershell
.\mvnw.cmd compile
```

En Windows no uses `mvn compile` salvo que hayas instalado Maven globalmente. Usa `.\mvnw.cmd` desde la raíz del proyecto.

## Configuración y ejecución

### Demostración sin PostgreSQL

En Windows, desde la raíz del proyecto:

```powershell
$env:SPRING_PROFILES_ACTIVE = "demo"
.\mvnw.cmd spring-boot:run
```

En Linux/macOS:

```bash
SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run
```

Abre [http://localhost:8080](http://localhost:8080). Puedes crear clientes desde `/registro` y entrar como empleado con una cuenta de desarrollo. La base H2 de demostración vive solo mientras la aplicación está abierta: al detenerla, sus registros se eliminan. No uses este perfil para producción.

### Ejecución con Neon (perfil predeterminado)

Al ejecutar `SiwebEclipseApplication` desde VS Code, la configuración carga `.env` desde la raíz y activa Neon. También puedes iniciar desde PowerShell sin configurar un perfil explícito:

```powershell
.\mvnw.cmd spring-boot:run
```

El `.env` debe definir `NEON_DATASOURCE_URL`, `NEON_DATASOURCE_USERNAME` y `NEON_DATASOURCE_PASSWORD`. El perfil Neon mantiene `spring.jpa.hibernate.ddl-auto=none`: no crea ni modifica tablas automáticamente. Para usar otro perfil, actívalo explícitamente, por ejemplo `SPRING_PROFILES_ACTIVE=demo`. El checkout con validación manual está disponible sin cambiar de perfil. Para probar funciones internas de simulación sin cambiar de base de datos, activa el perfil adicional `pagos-simulacion` junto con Neon:

```powershell
$env:SPRING_PROFILES_ACTIVE = "neon,pagos-simulacion"
.\mvnw.cmd spring-boot:run
```

Esto conserva la base configurada en `.env`; no cobra ni procesa pagos reales. Para PostgreSQL local, usa `SPRING_PROFILES_ACTIVE=default,pagos-simulacion`. No actives este perfil en producción.

### Despliegue en Render

Se recomienda desplegar como **Web Service** usando el runtime **Docker**. Render detecta el `Dockerfile` de la raíz, construye la imagen y la ejecuta; el contenedor compila con Java 21 y ejecuta la aplicación con una imagen JRE, como usuario no root. `.dockerignore` excluye `.env`, los archivos del IDE y los artefactos locales de Maven. El `Dockerfile` debe permanecer versionado para que Render pueda construirlo.

En Docker local la aplicación escucha en `8080` si no defines `PORT`; en Render usa el `PORT` asignado por la plataforma. El contenedor fija la zona horaria del hotel (`America/Lima`) para que el calendario no muestre como pasadas horas que aún son futuras en Perú. Como `.env` no se copia a la imagen, pásalo explícitamente al ejecutar localmente con Neon:

```powershell
docker build -t siweb-eclipse:local .
docker run --name siweb-eclipse -p 8080:8080 --env-file .env siweb-eclipse:local
```

Para probar con H2 en vez de Neon, reemplaza `--env-file .env` por `-e SPRING_PROFILES_ACTIVE=demo`. Detén el contenedor con `docker stop siweb-eclipse`.

En las variables de entorno del servicio configura:

| Variable | Valor |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod,neon` |
| `NEON_DATASOURCE_URL` | URL JDBC de la base Neon |
| `NEON_DATASOURCE_USERNAME` | Usuario de Neon |
| `NEON_DATASOURCE_PASSWORD` | Contraseña de Neon |
| `GEMINI_API_KEY` | Opcional; clave de Gemini |
| `APIPERU_API_KEY` | Opcional; clave privada para autocompletar DNI |

Render proporciona `PORT`; Spring Boot lo usa y conserva `8080` como valor local de respaldo. No agregues `PORT` manualmente salvo que Render lo indique. Los perfiles `prod,neon` activan la cookie segura para HTTPS y mantienen `ddl-auto=none`. En esa combinación no se ejecutan `DemoCatalogInitializer`, `DataInitializer`, `RoomServiceDataInitializer` ni `ChatbotDemoDataInitializer`; el esquema y los datos iniciales deben estar preparados previamente en Neon. En particular, configura por un procedimiento seguro los roles y las cuentas reales de empleados: las contraseñas semilla no se cargan en producción.

### Consulta de DNI con API Perú

La integración es opcional; configura la clave en `.env` (ignorado por Git) o como variable del entorno de Render:

```properties
APIPERU_API_KEY=tu-clave-privada
APIPERU_LIMITE_MENSUAL=90
```

La clave se usa únicamente en el backend. Sin ella, la consulta responde que no está configurada y el usuario puede completar sus datos manualmente. La aplicación no guarda la respuesta del proveedor.

### API key de Gemini

El asistente usa la API de Gemini solo cuando hay una clave configurada. La clave vive en el archivo **`.env` de la raíz del proyecto**, que está en `.gitignore` y por lo tanto **nunca se sube a Git**:

```properties
# .env  (raíz del proyecto, ignorado por git)
GEMINI_API_KEY=tu-clave-aqui
```

`application.properties` lo importa con una sola línea y no guarda secretos:

```properties
spring.config.import=optional:file:./.env[.properties]
app.chat.api-key=${GEMINI_API_KEY:}
```

También sigue funcionando la variable de entorno, y **tiene prioridad sobre el `.env`**:

```powershell
$env:GEMINI_API_KEY = "<tu-clave>"
$env:SPRING_PROFILES_ACTIVE = "demo"
.\mvnw.cmd spring-boot:run
```

```bash
export GEMINI_API_KEY="<tu-clave>"
SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run
```

Notas importantes:

- `optional:` significa que si falta el `.env` la aplicación arranca igual. La ruta es relativa al **directorio de trabajo**, así que al ejecutar el `.jar` empaquetado desde otra carpeta no lo encontrará: en ese caso usa la variable de entorno.
- No escribas la clave en `application.properties`, en el README ni en el código; ese archivo sí está versionado.
- El modelo por defecto es `gemini-2.5-flash` y se cambia con `app.chat.modelo` (o la variable `GEMINI_MODEL`). `gemini-3.8-flash` existe pero el plan gratuito limita a 20 peticiones por día.
- El plan gratuito tiene cuota diaria. Cuando se agota, el asistente no se rompe: los clientes logueados caen en `CLIENTE_FALLBACK` con la respuesta predefinida y el log registra el detalle.
- Si la clave falta o Gemini falla, la aplicación sigue funcionando: los visitantes reciben las respuestas predefinidas del catálogo.

Otras variables del asistente, todas opcionales y con valores en `application.properties`: `app.chat.base-url`, `app.chat.timeout-ms`, `app.chat.max-historial`, `app.chat.max-entrada`, `app.chat.limite-publico-min`, `app.chat.limite-cliente-min` y `app.chat.max-mensajes-anonimos`. También se pueden definir en el `.env`.

Con los perfiles `demo` y `dev`, `ChatbotDemoDataInitializer` crea 3 tipos de suite, 2 modalidades, 6 tarifas y 8 habitaciones (4 disponibles) si las tablas están vacías. Esas suites también son las que alimentan el catálogo del asistente.

### Ejecución con PostgreSQL local

Usa esta opción si PostgreSQL está iniciado y ya existe la base `siweb_eclipse`. Activa explícitamente el perfil `default`; si no especificas perfil, la aplicación selecciona Neon. La conexión local usa `localhost:5432` como el usuario `postgres`.

En PowerShell, desde la raíz del proyecto, solicita la contraseña nueva de PostgreSQL de forma oculta y guárdala en la variable de entorno solo para esta ventana:

```powershell
$env:SPRING_PROFILES_ACTIVE = "default"
$secure = Read-Host "Contraseña de PostgreSQL" -AsSecureString
$env:SPRING_DATASOURCE_PASSWORD = [System.Net.NetworkCredential]::new("", $secure).Password
.\mvnw.cmd spring-boot:run
```

Deja esa ventana abierta mientras uses la aplicación y abre [http://localhost:8080](http://localhost:8080). Para detenerla, presiona `Ctrl+C` en la terminal.

Si ya configuraste `SPRING_DATASOURCE_PASSWORD` en esa misma ventana, no necesitas volver a introducirla; conserva `SPRING_PROFILES_ACTIVE=default` y ejecuta `.\mvnw.cmd spring-boot:run`. Si habías iniciado la aplicación con otro perfil, detenla y abre una terminal nueva antes de seguir estos pasos.

En Linux/macOS:

```bash
read -s -p "Contraseña de PostgreSQL: " SPRING_DATASOURCE_PASSWORD
echo
export SPRING_PROFILES_ACTIVE=default
export SPRING_DATASOURCE_PASSWORD
./mvnw spring-boot:run
```

Abre [http://localhost:8080](http://localhost:8080). No abras `src/main/resources/static/index.html` directamente como archivo: sus rutas `/login` y `/registro` requieren que Spring Boot esté sirviendo la aplicación.

La configuración local usa `jdbc:postgresql://localhost:5432/siweb_eclipse` y el usuario `postgres`. La contraseña se lee de `SPRING_DATASOURCE_PASSWORD`; no escribas la contraseña real en este README, en el código ni en el chat.

Si la base todavía no existe, créala una vez desde `psql` o pgAdmin:

```sql
CREATE DATABASE siweb_eclipse;
```

Al iniciar, `spring.jpa.hibernate.ddl-auto=update` crea/actualiza las tablas a partir de las entidades. No borra las tablas en el perfil PostgreSQL. Haz una copia de seguridad antes de ejecutar cambios de esquema sobre datos importantes.

### Validaciones del registro

- El correo se normaliza a minúsculas, debe pertenecer a un dominio permitido y ese dominio debe publicar registros MX. Por defecto se aceptan `gmail.com`, `hotmail.com`, `outlook.com` y `yahoo.com`; configura otros mediante `APP_AUTH_EMAIL_DOMINIOS_PERMITIDOS` (lista separada por comas).
- Se rechazan algunos dominios temporales conocidos. La lista se puede ajustar con `APP_AUTH_EMAIL_DOMINIOS_DESECHABLES`.
- El DNI debe tener 8 dígitos; CE y pasaporte aceptan de 6 a 20 caracteres alfanuméricos.
- El autocompletado se activa automáticamente al completar un DNI peruano válido. El backend envía solo el DNI (no otros campos) a API Perú y devuelve solo nombres y apellidos; la respuesta no se almacena. API Perú es un proveedor privado ajeno a RENIEC y su política de privacidad sigue enlazada en la política del hotel; el formulario no muestra una descripción adicional junto al campo de documento. Configura `APIPERU_API_KEY` en `.env` o en Render; sin clave, el formulario permite completar los datos manualmente.
- Para proteger el plan gratuito, la aplicación limita las consultas a 5 por hora y dirección IP y a 90 por mes por instancia (deja un margen frente a las 100 consultas gratuitas anunciadas por API Perú). El contador es local a la instancia y se reinicia al reiniciar el proceso o cambiar de mes; el límite del proveedor sigue siendo el definitivo. Puedes ajustar el tope interno con `APIPERU_LIMITE_MENSUAL`.
- El teléfono se guarda en formato E.164, por ejemplo `+51999123456`, y debe ser único. El formulario valida de forma estricta según el país elegido en el selector de prefijo (Perú: 9 dígitos que empiezan con 9; los demás países usan las longitudes oficiales) y el backend lo confirma con libphonenumber más una regla estricta para Perú. El campo solo admite dígitos (y un `+` inicial): letras o símbolos se rechazan en el formulario con un mensaje en rojo.
- El formulario comprueba correo, documento y teléfono al salir de cada campo. La consulta usa `GET /api/auth/client/disponibilidad`, no almacena en caché sus respuestas y limita a 30 consultas por minuto y dirección IP en cada instancia. Como GET incluye el valor consultado en la URL, no habilites registros de acceso que almacenen sus query strings en servidores o proxies.
- Para nuevas contraseñas de clientes se requieren entre 8 y 20 caracteres; la lista local de claves prohibidas en `src/main/resources/security/claves-prohibidas.txt` bloquea claves conocidas y también se rechazan contraseñas que contengan datos personales. El formulario muestra un indicador compacto de fortaleza, sin checklist de recomendaciones. BCrypt mantiene el límite técnico de 72 bytes UTF-8.
- La lista de claves prohibidas incluida es una lista local compacta, no contiene 1.000 entradas. Para producción, incorpora y mantén una lista institucional revisada antes de afirmar que se bloquean las 1.000 contraseñas más usadas.
- Antes de reiniciar PostgreSQL después de añadir la restricción de teléfono, comprueba si hay valores duplicados existentes:

```sql
SELECT telefono, COUNT(*)
FROM cliente
GROUP BY telefono
HAVING COUNT(*) > 1;
```

Si aparecen filas, no las borres automáticamente: conserva los datos y resuelve los duplicados antes de aplicar la restricción única.

### Cuentas de empleado de desarrollo

`DataInitializer` crea estas cuentas si no existen:

| Usuario | Contraseña | Rol |
| --- | --- | --- |
| `admin` | Configurada por `APP_SEED_ADMIN_PASSWORD` | `ADMIN` |
| `recepcion1` | Configurada por `APP_SEED_RECEPCION_PASSWORD` | `RECEPCION` |
| `limpieza1` | Configurada por `APP_SEED_LIMPIEZA_PASSWORD` | `LIMPIEZA` |
| `roomservice1` | Configurada por `APP_SEED_ROOMSERVICE_PASSWORD` | `ROOMSERVICE` |

El inicializador se ejecuta solo con los perfiles `demo`, `dev` o `default` explícito; no se ejecuta con Neon ni `prod`. Las contraseñas semilla no tienen valores predeterminados en el código. Cada cuenta se crea solo si su propia variable de contraseña está configurada y el usuario aún no existe; las cuentas existentes no se modifican.

En el portal, recepción accede al rack, check-out y Room Service; limpieza accede a Limpieza móvil y Reportar averías; Room Service accede a comandas y stock. El feed de notificaciones muestra todas las novedades a administración/recepción, check-outs y órdenes de limpieza a limpieza, y comandas a Room Service.

En PowerShell, configura cada clave de desarrollo con una entrada oculta antes de iniciar con perfil `demo` o `dev`:

```powershell
foreach ($variable in @("APP_SEED_ADMIN_PASSWORD", "APP_SEED_RECEPCION_PASSWORD", "APP_SEED_LIMPIEZA_PASSWORD", "APP_SEED_ROOMSERVICE_PASSWORD")) {
    $secure = Read-Host "Contraseña para $variable" -AsSecureString
    [Environment]::SetEnvironmentVariable($variable, [System.Net.NetworkCredential]::new("", $secure).Password, "Process")
}
```

La API requiere CSRF también para login, registro y cierre de sesión. La interfaz obtiene el token de `GET /api/auth/csrf` y lo envía en el encabezado `X-XSRF-TOKEN`. Las sesiones expiran tras 30 minutos de inactividad; la cookie es `HttpOnly` y `SameSite=Lax`. La cookie solo lleva `Secure` cuando se activa el perfil `prod`, por lo que ese perfil debe servirse por HTTPS.

Tras cinco fallos para la misma combinación de IP e identidad, los siguientes intentos quedan bloqueados 3 minutos. El mensaje indica el tiempo restante; los contadores son locales a cada instancia y se borran al reiniciarla, por lo que un despliegue con varias instancias debe mover este control a almacenamiento compartido antes de depender de él como barrera distribuida.

Son credenciales de desarrollo; cámbialas antes de cualquier despliegue. Las cuentas de cliente se crean desde `/registro`.

Los clientes que ya existían antes de añadir contraseña pueden tener `password_hash` vacío. Esas cuentas no pueden iniciar sesión hasta que exista un flujo administrativo para definirles una contraseña; no se les asigna una contraseña predeterminada.

## Seguridad y límites

- Los logins y registro crean sesiones HTTP; el navegador conserva la cookie de sesión.
- Las contraseñas se guardan con BCrypt. Nunca guardes contraseñas en texto plano ni subas secretos a Git.
- El cliente debe usar el endpoint `/api/auth/client/me` y el empleado `/api/auth/me` para consultar su sesión.
- El endpoint de logout API es `POST /api/auth/logout`. La cadena web también reconoce `POST /logout` y al cerrar sesión lleva a la página principal `/`.
- El perfil `demo` es solo local: H2 usa memoria y se pierde al apagar la JVM.
- El asistente no exige sesión: los límites por IP y por conversación evitan el abuso, pero los contadores viven en memoria y no son un control distribuido.
- `GEMINI_API_KEY` se guarda en `.env` (ignorado por git) o en una variable de entorno; sin clave la aplicación funciona igual con respuestas predefinidas.
- El asistente no deriva con recepción: responde con las suites disponibles y enlaces Ver al catálogo; `ColaDerivacionStore` queda inactiva y `estadoCola` siempre en `SIN_COLA`.
- No hay recuperación de contraseña; los límites de login y reenvío se mantienen en memoria/locales a cada instancia.
- El login confirma la autenticación en la misma página; no hay dashboards de cliente/empleado conectados todavía.
- No despliegues con las credenciales semilla. Configura HTTPS, cookies `Secure`, secretos externos y monitoreo antes de producción.

## Solución de problemas

| Síntoma | Causa habitual | Qué revisar |
| --- | --- | --- |
| `localhost:8080` rechaza la conexión | Spring Boot no está iniciado o terminó con error. | Mantén abierta la terminal de `spring-boot:run` y revisa el primer error del log. |
| La página queda en blanco o muestra “Prohibido” al abrir el HTML | Se abrió `index.html` como archivo local. | Usa `http://localhost:8080`; las rutas `/login` y `/registro` necesitan Spring. |
| `password authentication failed for user postgres` | `SPRING_DATASOURCE_PASSWORD` no coincide con la contraseña local de PostgreSQL. | Vuelve a configurar la variable y reinicia Spring. No pongas el secreto en el README ni en el chat. |
| `database siweb_eclipse does not exist` | Falta crear la base vacía. | Ejecuta `CREATE DATABASE siweb_eclipse;` con un usuario autorizado. |
| `Port 8080 already in use` | Otro proceso usa el puerto. | En PowerShell: `$env:SERVER_PORT = "8081"`; luego ejecuta Maven y abre `http://localhost:8081`. |
| Cliente recibe “Credenciales inválidas” | Correo/contraseña incorrectos, cuenta creada solo en otra base o H2 reiniciado. | Usa el mismo perfil/base donde se registró; en demo crea la cuenta de nuevo tras reiniciar. |
| “Ya existe una cuenta con ese correo/documento” | Email o documento ya registrados. | Usa los datos de la cuenta existente o un email/documento distinto. |
| Login de empleado no acepta el email | Empleados se autentican con username, no correo. | Usa `admin`, `recepcion1`, `limpieza1` o `roomservice1` en modo demo. |

Para cambiar de demo a Neon, detén el proceso demo e inicia la aplicación sin un perfil explícito; asegúrate de tener las variables Neon en `.env`. Para cambiar de demo a PostgreSQL local, activa `SPRING_PROFILES_ACTIVE=default` y configura `SPRING_DATASOURCE_PASSWORD`. Los datos de H2 no se transfieren a las bases PostgreSQL automáticamente.

## Pruebas

Ejecutar toda la suite:

```powershell
.\mvnw.cmd test
```

En Linux/macOS:

```bash
./mvnw test
```

Las pruebas de contexto e integración configuran H2 en memoria. No requieren credenciales de Neon ni PostgreSQL y no deben escribir en esas bases (`SiwebEclipseApplicationTests`, `DemoCatalogInitializerTest` y `ChatbotApiIntegrationTest` declaran su propio H2 en línea).

Las pruebas del perfil cubren el controlador (`ClientePerfilControllerTest`, 12 casos: página, API, CSRF, validación, boleta y borrado), el servicio (`ClientePerfilServiceImplTest`, 6 casos: reserva activa, IGV y boleta) y la cuenta (`ClienteAuthServiceImplTest`, 11 casos: registro reactivo, edición, baja y disponibilidad).

Las pruebas del asistente cubren la clasificación de intenciones, el límite de mensajes, la cola de derivación, el servicio y el contrato JSON del controlador; `ChatbotApiIntegrationTest` arranca el contexto completo con el perfil `demo` y verifica catálogo, límite 429 y accesos públicos.

## Estructura del proyecto

```text
src/
  main/
    java/pe/com/eclipsesuites/
      config/
      controller/
      dao/
      dto/
      entity/
      service/
      util/
    resources/
      static/css/
      static/js/
      templates/
  test/java/pe/com/eclipsesuites/
```

## Git

Crear una rama:

```bash
git checkout -b nombre-de-la-rama
```

Guardar y subir cambios:

```bash
git add .
git commit -m "Describe el cambio"
git push --set-upstream origin nombre-de-la-rama
```

## Licencia

Proyecto académico / interno del equipo. Ajustar según corresponda.
