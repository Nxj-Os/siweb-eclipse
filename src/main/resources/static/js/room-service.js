/* Carta de room service para el huésped (Figma C-09).
 * La API limita la carta y los pedidos al check-in vigente del huésped
 * o a un QR activo. Carrito local y seguimiento periódico de pedidos. */

(function () {
    "use strict";

    const ETIQUETAS_ESTADO = {
        RECIBIDO: "Recibido",
        EN_PREPARACION: "En preparación",
        CONTROLADO: "Controlado",
        ENTREGADO: "Entregado"
    };
    const ORDEN_ESTADOS = ["RECIBIDO", "EN_PREPARACION", "CONTROLADO", "ENTREGADO"];
    const INTERVALO_ACTUALIZACION_MS = 10000;
    const EMOJI_CATEGORIA = {
        "Entradas": "🥗",
        "Platos fuertes": "🍛",
        "Bebidas": "🥤",
        "Postres": "🍰",
        "Snacks": "🍟",
        "Consumibles": "🧊",
        "Amenities": "🧴"
    };

    // QR opcional en URL: un cliente autenticado puede usar su check-in activo.
    const token = new URLSearchParams(window.location.search).get("token");

    const estado = {
        categorias: [],
        productos: [],
        carrito: new Map(),
        categoriaActiva: null,
        consulta: "",
        codigoPedido: null,
        estadoPedido: null,
        pedidoActual: null,
        metodoPago: null,
        temporizador: null,
        temporizadorAcceso: null,
        suiteEntrega: null
    };

    // ------------------------------------------------------- helpers

    function porId(id) {
        return document.getElementById(id);
    }

    function crear(tag, clase, texto) {
        const nodo = document.createElement(tag);
        if (clase) {
            nodo.className = clase;
        }
        if (texto !== undefined && texto !== null) {
            nodo.textContent = texto;
        }
        return nodo;
    }

    function formatoSoles(valor) {
        return "S/ " + Number(valor || 0).toFixed(2);
    }

    function mostrarAviso(mensaje, exito) {
        const aviso = porId("aviso-global");
        aviso.textContent = mensaje;
        aviso.classList.toggle("aviso-global--exito", Boolean(exito));
        aviso.hidden = false;
        window.clearTimeout(mostrarAviso.temporizador);
        mostrarAviso.temporizador = window.setTimeout(() => {
            aviso.hidden = true;
        }, 5000);
    }

    function bloquearAccesoRoomService(mensaje) {
        window.clearInterval(estado.temporizador);
        window.clearInterval(estado.temporizadorAcceso);
        porId("vista-carta").hidden = true;
        const acceso = porId("acceso-roomservice");
        acceso.querySelector("p").textContent = mensaje
            || "El room service solo está disponible durante una estadía con check-in vigente.";
        acceso.hidden = false;
    }

    let promesaCsrf = null;

    async function obtenerTokenCsrf() {
        if (!promesaCsrf) {
            promesaCsrf = fetch("/api/auth/csrf", {
                headers: { Accept: "application/json" }
            })
                .then(async (respuesta) => {
                    if (!respuesta.ok) {
                        throw new Error("No se pudo obtener el token de seguridad");
                    }
                    const datos = await respuesta.json();
                    return datos.token;
                })
                .catch((error) => {
                    promesaCsrf = null;
                    throw error;
                });
        }
        return promesaCsrf;
    }

    async function apiJson(ruta, opciones) {
        const config = opciones || {};
        const metodo = (config.metodo || "GET").toUpperCase();
        const encabezados = { Accept: "application/json" };

        if (metodo !== "GET" && metodo !== "HEAD") {
            encabezados["X-XSRF-TOKEN"] = await obtenerTokenCsrf();
            encabezados["Content-Type"] = "application/json";
        }

        let respuesta;
        try {
            respuesta = await fetch(ruta, {
                method: metodo,
                headers: encabezados,
                body: config.cuerpo ? JSON.stringify(config.cuerpo) : undefined
            });
        } catch (error) {
            throw new Error("No se pudo conectar con el servicio. Intenta nuevamente.");
        }

        const datos = await respuesta.json().catch(() => ({}));
        if (!respuesta.ok) {
            const fallo = new Error(
                datos.mensaje || datos.error || "No se pudo completar la solicitud."
            );
            fallo.status = respuesta.status;
            fallo.detalles = datos.detalles || null;
            throw fallo;
        }
        return datos;
    }

    // ------------------------------------------------------- acceso

    function renderSelectorSuites(carta) {
        const selector = porId("suite-entrega");
        selector.replaceChildren();

        const suites = carta.suitesDisponibles || [];
        if (suites.length === 0) {
            const vacio = crear("option", null, "No hay suites ocupadas");
            vacio.value = "";
            selector.appendChild(vacio);
            selector.disabled = true;
            return;
        }

        suites.forEach((numHabitacion) => {
            const opcion = crear("option", null, "Suite " + numHabitacion);
            opcion.value = numHabitacion;
            selector.appendChild(opcion);
        });

        const preseleccion = carta.numHabitacion;
        selector.value = preseleccion;
        estado.suiteEntrega = preseleccion;
        selector.disabled = suites.length <= 1;
        selector.addEventListener("change", () => {
            estado.suiteEntrega = selector.value || null;
        });
    }

    // ------------------------------------------------------- carta

    async function cargarCarta() {
        const consultaToken = token
            ? "?token=" + encodeURIComponent(token)
            : "";
        const carta = await apiJson("/api/roomservice/menu" + consultaToken);
        estado.categorias = carta.categorias || [];
        estado.productos = carta.productos || [];

        const badge = porId("badge-suite");
        if (carta.numHabitacion) {
            badge.textContent = "Suite " + carta.numHabitacion;
            badge.hidden = false;
        } else {
            badge.hidden = true;
        }

        renderSelectorSuites(carta);
        renderCategorias();
        renderProductos();
        porId("acceso-roomservice").hidden = true;
        porId("vista-carta").hidden = false;
        window.clearInterval(estado.temporizadorAcceso);
        estado.temporizadorAcceso = window.setInterval(
            verificarAcceso, 30000);
    }

    async function verificarAcceso() {
        const consultaToken = token
            ? "?token=" + encodeURIComponent(token)
            : "";
        try {
            await apiJson("/api/roomservice/acceso" + consultaToken);
        } catch (error) {
            if (error.status === 403) {
                bloquearAccesoRoomService(error.message);
                return;
            }
            console.error("Validación de acceso a room service:", error);
        }
    }

    function renderCategorias() {
        const contenedor = porId("categorias");
        contenedor.replaceChildren();

        const botonTodas = crear("button", "chip", "Todas");
        botonTodas.type = "button";
        botonTodas.classList.toggle("chip--activo", estado.categoriaActiva === null);
        botonTodas.addEventListener("click", () => {
            estado.categoriaActiva = null;
            renderCategorias();
            renderProductos();
        });
        contenedor.appendChild(botonTodas);

        estado.categorias.forEach((categoria) => {
            const boton = crear("button", "chip", categoria.nombre);
            boton.type = "button";
            boton.classList.toggle(
                "chip--activo",
                estado.categoriaActiva === categoria.idCategoria
            );
            boton.addEventListener("click", () => {
                estado.categoriaActiva = categoria.idCategoria;
                renderCategorias();
                renderProductos();
            });
            contenedor.appendChild(boton);
        });
    }

    function productosFiltrados() {
        const consulta = estado.consulta.trim().toLowerCase();
        return estado.productos.filter((producto) => {
            const coincideCategoria =
                estado.categoriaActiva === null ||
                producto.idCategoria === estado.categoriaActiva;
            const texto = (
                producto.nombre +
                " " +
                (producto.descripcion || "")
            ).toLowerCase();
            return coincideCategoria && (!consulta || texto.includes(consulta));
        });
    }

    function emojiDeProducto(producto) {
        if (producto.imagen && /https?:|^\/(img|images)\//.test(producto.imagen)) {
            return null;
        }
        if (producto.imagen) {
            return producto.imagen;
        }
        return EMOJI_CATEGORIA[producto.categoria] || "🍽️";
    }

    function renderProductos() {
        const contenedor = porId("productos");
        contenedor.replaceChildren();
        const filtrados = productosFiltrados();
        porId("productos-vacios").hidden = filtrados.length > 0;

        filtrados.forEach((producto) => {
            contenedor.appendChild(tarjetaProducto(producto));
        });
    }

    function tarjetaProducto(producto) {
        const enCarrito = estado.carrito.get(producto.idProducto);
        const restante = Math.max(0, (producto.stockDisponible || 0) - (enCarrito || 0));
        const agotado = producto.stockDisponible <= 0;

        const tarjeta = crear("article", "producto");

        const imagen = crear("div", "producto__imagen");
        const emoji = emojiDeProducto(producto);
        if (emoji) {
            imagen.textContent = emoji;
        } else {
            const img = document.createElement("img");
            img.src = producto.imagen;
            img.alt = producto.nombre;
            img.loading = "lazy";
            // Si la foto externa no carga, se muestra el emoji de la categoría.
            img.addEventListener("error", () => {
                imagen.textContent =
                    EMOJI_CATEGORIA[producto.categoria] || "🍽️";
            });
            imagen.appendChild(img);
        }
        tarjeta.appendChild(imagen);

        const stock = crear(
            "span",
            "producto__stock",
            agotado ? "Agotado" : "Quedan " + producto.stockDisponible
        );
        if (agotado) {
            stock.classList.add("producto__stock--agotado");
        } else if (producto.stockDisponible <= 3) {
            stock.classList.add("producto__stock--bajo");
        }
        tarjeta.appendChild(stock);

        const cuerpo = crear("div", "producto__cuerpo");
        cuerpo.appendChild(crear("h3", "producto__nombre", producto.nombre));
        if (producto.descripcion) {
            cuerpo.appendChild(
                crear("p", "producto__descripcion", producto.descripcion)
            );
        }

        const pie = crear("div", "producto__pie");
        pie.appendChild(
            crear("span", "producto__precio", formatoSoles(producto.precio))
        );

        if (enCarrito) {
            pie.appendChild(
                crear("span", "producto__cantidad", enCarrito + " en pedido")
            );
        }

        const boton = crear("button", "producto__agregar", "+");
        boton.type = "button";
        boton.setAttribute("aria-label", "Agregar " + producto.nombre + " al pedido");
        boton.disabled = agotado || restante <= 0;
        boton.addEventListener("click", () => agregarAlCarrito(producto));
        pie.appendChild(boton);

        cuerpo.appendChild(pie);
        tarjeta.appendChild(cuerpo);
        return tarjeta;
    }

    // ------------------------------------------------------ carrito

    function agregarAlCarrito(producto) {
        const actual = estado.carrito.get(producto.idProducto) || 0;
        if (actual >= producto.stockDisponible) {
            mostrarAviso(
                "Solo quedan " + producto.stockDisponible + " de " + producto.nombre + "."
            );
            return;
        }
        estado.carrito.set(producto.idProducto, actual + 1);
        renderProductos();
        renderCarrito();
    }

    function cambiarCantidad(idProducto, delta) {
        const producto = estado.productos.find((p) => p.idProducto === idProducto);
        const actual = estado.carrito.get(idProducto) || 0;
        const nueva = actual + delta;

        if (nueva <= 0) {
            estado.carrito.delete(idProducto);
        } else if (producto && nueva > producto.stockDisponible) {
            mostrarAviso(
                "Solo quedan " + producto.stockDisponible + " de " + producto.nombre + "."
            );
            return;
        } else {
            estado.carrito.set(idProducto, nueva);
        }
        renderProductos();
        renderCarrito();
    }

    function montoDelCarrito() {
        let monto = 0;
        estado.carrito.forEach((cantidad, idProducto) => {
            const producto = estado.productos.find((p) => p.idProducto === idProducto);
            if (producto) {
                monto += Number(producto.precio) * cantidad;
            }
        });
        return monto;
    }

    function renderCarrito() {
        const lista = porId("carrito-lista");
        lista.replaceChildren();

        if (estado.carrito.size === 0) {
            const vacio = crear("p", "carrito__vacio");
            vacio.innerHTML = "Tu pedido está vacío.<br>Agrega productos de la carta.";
            lista.appendChild(vacio);
            porId("carrito-totales").hidden = true;
            actualizarBotonSolicitar();
            return;
        }

        estado.carrito.forEach((cantidad, idProducto) => {
            const producto = estado.productos.find((p) => p.idProducto === idProducto);
            if (!producto) {
                return;
            }

            const fila = crear("div", "carrito-item");
            fila.appendChild(crear("span", "carrito-item__nombre", producto.nombre));
            fila.appendChild(
                crear(
                    "span",
                    "carrito-item__subtotal",
                    formatoSoles(Number(producto.precio) * cantidad)
                )
            );

            const controles = crear("div", "carrito-item__controles");
            const restar = crear("button", "cant-btn", "−");
            restar.type = "button";
            restar.setAttribute("aria-label", "Quitar uno de " + producto.nombre);
            restar.addEventListener("click", () => cambiarCantidad(idProducto, -1));

            const sumar = crear("button", "cant-btn", "+");
            sumar.type = "button";
            sumar.setAttribute("aria-label", "Agregar uno de " + producto.nombre);
            sumar.addEventListener("click", () => cambiarCantidad(idProducto, 1));

            const quitar = crear("button", "carrito-item__quitar", "Quitar");
            quitar.type = "button";
            quitar.addEventListener("click", () => cambiarCantidad(idProducto, -cantidad));

            controles.appendChild(restar);
            controles.appendChild(
                crear("span", "carrito-item__cantidad", String(cantidad))
            );
            controles.appendChild(sumar);
            controles.appendChild(quitar);
            fila.appendChild(controles);

            lista.appendChild(fila);
        });

        porId("carrito-monto").textContent = formatoSoles(montoDelCarrito());
        porId("carrito-totales").hidden = false;
        actualizarBotonSolicitar();
    }

    function metodoPagoSeleccionado() {
        const marcado = document.querySelector('input[name="metodo-pago"]:checked');
        return marcado ? marcado.value : null;
    }

    function actualizarBotonSolicitar() {
        const boton = porId("btn-solicitar");
        boton.disabled = estado.carrito.size === 0 || !metodoPagoSeleccionado();
    }

    // ------------------------------------------------------ boleta

    function formatearFechaBoleta(iso) {
        if (!iso) {
            return "—";
        }
        const fecha = new Date(iso);
        if (Number.isNaN(fecha.getTime())) {
            return "—";
        }
        return fecha.toLocaleString("es-PE", {
            day: "2-digit",
            month: "2-digit",
            year: "numeric",
            hour: "2-digit",
            minute: "2-digit"
        });
    }

    function mostrarBoleta(pedido) {
        if (!pedido) {
            return;
        }
        estado.pedidoActual = pedido;
        porId("boleta-codigo").textContent = pedido.codigo || "—";
        porId("boleta-fecha").textContent = formatearFechaBoleta(pedido.fHPedido);
        porId("boleta-suite").textContent = pedido.numHabitacion
            ? "Suite " + pedido.numHabitacion
            : "—";
        porId("boleta-metodo").textContent = pedido.metodoPagoEtiqueta
            || pedido.metodoPago
            || "—";

        const cuerpo = porId("boleta-items");
        cuerpo.replaceChildren();
        (pedido.items || []).forEach((item) => {
            const fila = document.createElement("tr");
            const nombre = document.createElement("td");
            nombre.textContent = item.nombre || "—";
            const cantidad = document.createElement("td");
            cantidad.textContent = String(item.cantidad != null ? item.cantidad : "—");
            const subtotal = document.createElement("td");
            subtotal.textContent = formatoSoles(item.subtotal);
            fila.appendChild(nombre);
            fila.appendChild(cantidad);
            fila.appendChild(subtotal);
            cuerpo.appendChild(fila);
        });

        porId("boleta-total").textContent = formatoSoles(pedido.montoTotal);
        porId("boleta-overlay").hidden = false;
        porId("boleta-cerrar").focus();
    }

    function ocultarBoleta() {
        porId("boleta-overlay").hidden = true;
    }

    // -------------------------------------------------- enviar pedido

    async function enviarPedido() {
        if (estado.carrito.size === 0) {
            return;
        }
        const metodo = metodoPagoSeleccionado();
        if (!metodo) {
            mostrarAviso("Elige cómo pagarás al recibir: Yape, efectivo o tarjeta.");
            return;
        }
        const boton = porId("btn-solicitar");
        boton.disabled = true;
        boton.textContent = "Enviando…";

        const items = [];
        estado.carrito.forEach((cantidad, idProducto) => {
            items.push({ idProducto: idProducto, cantidad: cantidad });
        });

        try {
            const pedido = await apiJson("/api/roomservice/pedidos", {
                metodo: "POST",
                cuerpo: {
                    token: token || undefined,
                    numHabitacion: estado.suiteEntrega || undefined,
                    metodoPago: metodo,
                    items: items
                }
            });
            estado.codigoPedido = pedido.codigo;
            estado.estadoPedido = pedido.estado;
            estado.metodoPago = pedido.metodoPago || metodo;
            estado.carrito.clear();
            renderCarrito();
            renderProductos();
            mostrarEstadoPedido(pedido, true);
            mostrarBoleta(pedido);
            mostrarAviso("Pedido " + pedido.codigo + " enviado. ¡Buen provecho!", true);
        } catch (error) {
            if (error.status === 403) {
                bloquearAccesoRoomService(error.message);
                return;
            }
            if (error.status === 409 && error.detalles) {
                const idAgotado = estado.productos.find(
                    (p) => p.nombre === error.detalles.producto
                );
                if (idAgotado) {
                    idAgotado.stockDisponible = Number(error.detalles.stockDisponible);
                }
                const enCarrito = [];
                estado.carrito.forEach((cantidad, id) => enCarrito.push(id));
                enCarrito.forEach((id) => {
                    const producto = estado.productos.find((p) => p.idProducto === id);
                    if (producto && (estado.carrito.get(id) || 0) > producto.stockDisponible) {
                        if (producto.stockDisponible <= 0) {
                            estado.carrito.delete(id);
                        } else {
                            estado.carrito.set(id, producto.stockDisponible);
                        }
                    }
                });
                renderProductos();
                renderCarrito();
            }
            mostrarAviso(error.message);
        } finally {
            boton.textContent = "Solicitar pedido";
            actualizarBotonSolicitar();
        }
    }

    // ------------------------------------------- estado del pedido

    function mostrarEstadoPedido(pedido, reiniciar) {
        window.clearInterval(estado.temporizador);
        estado.codigoPedido = pedido.codigo;
        estado.estadoPedido = pedido.estado;
        estado.pedidoActual = pedido;
        if (pedido.metodoPago) {
            estado.metodoPago = pedido.metodoPago;
        }

        porId("modo-carrito").hidden = true;
        porId("modo-estado").hidden = false;

        const indiceActual = ORDEN_ESTADOS.indexOf(pedido.estado);
        document.querySelectorAll("#checklist .checklist__paso").forEach((paso) => {
            const indice = ORDEN_ESTADOS.indexOf(paso.dataset.estado);
            paso.classList.toggle("checklist__paso--hecho", indice <= indiceActual);
            paso.classList.toggle(
                "checklist__paso--actual",
                indice === indiceActual && indiceActual < ORDEN_ESTADOS.length - 1
            );
        });

        const listaItems = porId("estado-items");
        listaItems.replaceChildren();
        (pedido.items || []).forEach((item) => {
            listaItems.appendChild(
                crear("li", null, item.nombre + " (" + item.cantidad + ")")
            );
        });

        porId("estado-monto").textContent = formatoSoles(pedido.montoTotal);
        porId("estado-codigo").textContent = pedido.codigo;

        const bloquePago = porId("estado-pago");
        const etiquetaMetodo = pedido.metodoPagoEtiqueta || pedido.metodoPago;
        if (etiquetaMetodo) {
            porId("estado-metodo").textContent = etiquetaMetodo;
            bloquePago.hidden = false;
        } else {
            bloquePago.hidden = true;
        }

        const aviso = porId("estado-aviso");
        if (pedido.estado === "ENTREGADO") {
            aviso.innerHTML =
                '<i class="bi bi-check2-circle" aria-hidden="true"></i> Pedido entregado. Paga al recibir. ¡Gracias!';
            window.clearInterval(estado.temporizador);
        } else {
            aviso.innerHTML =
                '<i class="bi bi-arrow-repeat" aria-hidden="true"></i> Actualizamos el estado automáticamente. Pagas al recibir.';
        }

        if (reiniciar && pedido.estado !== "ENTREGADO") {
            estado.temporizador = window.setInterval(
                consultarEstadoPedido,
                INTERVALO_ACTUALIZACION_MS
            );
        }
    }

    async function consultarEstadoPedido() {
        if (!estado.codigoPedido) {
            return;
        }
        try {
            const consulta = token
                ? "?token=" + encodeURIComponent(token)
                : "";
            const pedido = await apiJson(
                "/api/roomservice/pedidos/" +
                    encodeURIComponent(estado.codigoPedido) +
                    consulta
            );
            if (pedido.estado !== estado.estadoPedido) {
                mostrarEstadoPedido(pedido, true);
            } else {
                estado.pedidoActual = pedido;
            }
        } catch (error) {
            if (error.status === 403) {
                bloquearAccesoRoomService(error.message);
            } else if (error.status === 404) {
                window.clearInterval(estado.temporizador);
            }
            // Los fallos transitorios se ignoran: reintentará el próximo ciclo.
        }
    }

    function volverALaCarta() {
        window.clearInterval(estado.temporizador);
        estado.codigoPedido = null;
        estado.estadoPedido = null;
        estado.pedidoActual = null;
        estado.metodoPago = null;
        porId("modo-estado").hidden = true;
        porId("modo-carrito").hidden = false;
        renderCarrito();
        window.scrollTo({ top: 0, behavior: "smooth" });
    }

    // ------------------------------------------------------ arranque

    function conectarEventos() {
        let temporizadorBusqueda = null;
        porId("busqueda").addEventListener("input", (evento) => {
            window.clearTimeout(temporizadorBusqueda);
            temporizadorBusqueda = window.setTimeout(() => {
                estado.consulta = evento.target.value;
                renderProductos();
            }, 250);
        });

        document.querySelectorAll('input[name="metodo-pago"]').forEach((radio) => {
            radio.addEventListener("change", actualizarBotonSolicitar);
        });

        porId("btn-solicitar").addEventListener("click", enviarPedido);
        porId("btn-otro").addEventListener("click", volverALaCarta);
        porId("btn-boleta").addEventListener("click", () => {
            if (estado.pedidoActual) {
                mostrarBoleta(estado.pedidoActual);
            }
        });
        porId("boleta-cerrar").addEventListener("click", ocultarBoleta);
        porId("boleta-listo").addEventListener("click", ocultarBoleta);
        porId("boleta-overlay").addEventListener("click", (evento) => {
            if (evento.target === porId("boleta-overlay")) {
                ocultarBoleta();
            }
        });
        document.addEventListener("keydown", (evento) => {
            if (evento.key === "Escape" && !porId("boleta-overlay").hidden) {
                ocultarBoleta();
            }
        });
    }

    async function iniciar() {
        conectarEventos();

        try {
            await cargarCarta();
        } catch (error) {
            if (error.status === 403) {
                bloquearAccesoRoomService(error.message);
            } else {
                mostrarAviso(error.message);
            }
        }
    }

    document.addEventListener("DOMContentLoaded", iniciar);
})();
