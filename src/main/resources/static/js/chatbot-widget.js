(function () {
    "use strict";

    var BIENVENIDA = "Hola, soy el asistente de Eclipse Suites.\n" +
        "Puedo ayudarte con tarifas, disponibilidad, servicios y políticas de estadía.\n" +
        "¿Qué te gustaría saber?";

    var SUGERENCIAS = [
        "¿Cuánto cuesta una suite?",
        "¿Qué suites están disponibles?",
        "¿Qué servicios incluyen?",
        "¿Cuál es el horario de check-in?"
    ];

    var ETIQUETAS_MODO = {
        PUBLICO: "Modo visita · consultas guiadas",
        CLIENTE: "Asistente IA activo",
        CLIENTE_FALLBACK: "Asistente IA no disponible · respuestas guiadas"
    };

    var raiz = document.getElementById("eclipse-chat");
    if (raiz) {
        return;
    }

    inyectarEstilos();

    raiz = document.createElement("div");
    raiz.id = "eclipse-chat";
    raiz.innerHTML = [
        '<button type="button" class="eclipse-chat-fab" id="eclipse-chat-fab" ',
        'aria-controls="eclipse-chat-panel" aria-expanded="false">',
        '<span class="eclipse-chat-fab__robot" aria-hidden="true">',
        '<svg viewBox="0 0 32 32" width="22" height="22" focusable="false">',
        '<path fill="currentColor" d="M14 3h4v3h-4z"/>',
        '<path fill="currentColor" d="M15 5h2v2h-2z"/>',
        '<circle cx="16" cy="3" r="1.6" fill="currentColor"/>',
        '<rect x="4" y="8" width="24" height="18" rx="5" fill="currentColor"/>',
        '<rect x="2" y="12" width="3" height="8" rx="1.5" fill="currentColor"/>',
        '<rect x="27" y="12" width="3" height="8" rx="1.5" fill="currentColor"/>',
        '<circle cx="11.5" cy="15.5" r="2.4" fill="#101918"/>',
        '<circle cx="20.5" cy="15.5" r="2.4" fill="#101918"/>',
        '<path d="M11 21.5c1.4 1.2 3 1.8 5 1.8s3.6-.6 5-1.8" fill="none" ',
        'stroke="#101918" stroke-width="1.8" stroke-linecap="round"/>',
        "</svg>",
        "</span>",
        '<span class="eclipse-chat-fab__texto">Asistente</span>',
        "</button>",
        '<aside class="eclipse-chat-panel" id="eclipse-chat-panel" role="dialog" ',
        'aria-label="Asistente IA" aria-hidden="true">',
        '<header class="eclipse-chat-cabecera">',
        '<div class="eclipse-chat-cabecera__marca">',
        '<span class="eclipse-chat-cabecera__robot" aria-hidden="true">',
        '<svg viewBox="0 0 32 32" width="28" height="28" focusable="false">',
        '<path fill="currentColor" d="M14 3h4v3h-4z"/>',
        '<path fill="currentColor" d="M15 5h2v2h-2z"/>',
        '<circle cx="16" cy="3" r="1.6" fill="currentColor"/>',
        '<rect x="4" y="8" width="24" height="18" rx="5" fill="currentColor"/>',
        '<rect x="2" y="12" width="3" height="8" rx="1.5" fill="currentColor"/>',
        '<rect x="27" y="12" width="3" height="8" rx="1.5" fill="currentColor"/>',
        '<circle cx="11.5" cy="15.5" r="2.4" fill="#071514"/>',
        '<circle cx="20.5" cy="15.5" r="2.4" fill="#071514"/>',
        '<path d="M11 21.5c1.4 1.2 3 1.8 5 1.8s3.6-.6 5-1.8" fill="none" ',
        'stroke="#071514" stroke-width="1.8" stroke-linecap="round"/>',
        "</svg>",
        "</span>",
        "<div>",
        '<h2 class="eclipse-chat-cabecera__titulo">Asistente IA</h2>',
        '<p class="eclipse-chat-cabecera__sub" id="eclipse-chat-modo" hidden></p>',
        "</div>",
        "</div>",
        '<button type="button" class="eclipse-chat-cerrar" id="eclipse-chat-cerrar" ',
        'aria-label="Cerrar asistente">&times;</button>',
        "</header>",
        '<div class="eclipse-chat-mensajes" id="eclipse-chat-mensajes" role="log" ',
        'aria-live="polite"></div>',
        '<div class="eclipse-chat-sugerencias" id="eclipse-chat-sugerencias"></div>',
        '<form class="eclipse-chat-form" id="eclipse-chat-form" autocomplete="off">',
        '<input class="eclipse-chat-input" id="eclipse-chat-input" type="text" ',
        'placeholder="Escribe tu consulta" maxlength="600" aria-label="Escribe tu consulta">',
        '<button class="eclipse-chat-enviar" id="eclipse-chat-enviar" type="submit" ',
        'aria-label="Enviar mensaje">&#10148;</button>',
        "</form>",
        '<p class="eclipse-chat-pie">Pregunta por suites, tarifas o disponibilidad</p>',
        "</aside>"
    ].join("");
    document.body.appendChild(raiz);

    var fab = document.getElementById("eclipse-chat-fab");
    var panel = document.getElementById("eclipse-chat-panel");
    var cerrar = document.getElementById("eclipse-chat-cerrar");
    var zonaMensajes = document.getElementById("eclipse-chat-mensajes");
    var zonaSugerencias = document.getElementById("eclipse-chat-sugerencias");
    var formulario = document.getElementById("eclipse-chat-form");
    var entrada = document.getElementById("eclipse-chat-input");
    var botonEnviar = document.getElementById("eclipse-chat-enviar");
    var etiquetaModo = document.getElementById("eclipse-chat-modo");

    var tokenCsrf = null;
    var abierto = false;
    var cargado = false;
    var enviando = false;

    /* ---------- Seguridad y utilidades ---------- */

    function escapar(valor) {
        return String(valor == null ? "" : valor)
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;");
    }

    function formatear(texto) {
        return escapar(texto)
            .replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>")
            .replace(/\[([^\]]{1,60})\]\((\/[A-Za-z0-9_\-\/]{1,80})\)/g,
                '<a class="chat-ver-btn" href="$2">$1</a>')
            .replace(/\n/g, "<br>");
    }

    function inyectarEstilos() {
        if (document.querySelector('link[data-eclipse-chat]')) {
            return;
        }
        var enlace = document.createElement("link");
        enlace.rel = "stylesheet";
        enlace.href = "/css/chatbot-widget.css";
        enlace.setAttribute("data-eclipse-chat", "true");
        document.head.appendChild(enlace);
    }

    /* ---------- Red ---------- */

    async function obtenerTokenCsrf() {
        if (tokenCsrf) {
            return tokenCsrf;
        }
        var respuesta = await fetch("/api/auth/csrf", {
            method: "GET",
            credentials: "same-origin",
            cache: "no-store"
        });
        if (!respuesta.ok) {
            throw new Error("No se pudo preparar la protección de seguridad.");
        }
        var datos = await respuesta.json();
        tokenCsrf = datos.token;
        return tokenCsrf;
    }

    async function enviarJson(url, cuerpo) {
        var token = await obtenerTokenCsrf();
        var respuesta = await fetch(url, {
            method: "POST",
            credentials: "same-origin",
            headers: {
                "Content-Type": "application/json",
                "X-XSRF-TOKEN": token
            },
            body: JSON.stringify(cuerpo || {})
        });
        var datos = {};
        try {
            datos = await respuesta.json();
        } catch (e) {
            datos = {};
        }
        if (!respuesta.ok) {
            var error = new Error(datos.mensaje || datos.error ||
                "No se pudo completar la solicitud.");
            error.status = respuesta.status;
            throw error;
        }
        return datos;
    }

    async function obtenerJson(url) {
        var respuesta = await fetch(url, { credentials: "same-origin", cache: "no-store" });
        var datos = {};
        try {
            datos = await respuesta.json();
        } catch (e) {
            datos = {};
        }
        if (!respuesta.ok) {
            throw new Error(datos.mensaje || "No se pudo cargar la información.");
        }
        return datos;
    }

    /* ---------- Conversación ---------- */

    function agregarBurbuja(tipo, texto) {
        var burbuja = document.createElement("div");
        burbuja.className = "eclipse-chat-burbuja eclipse-chat-burbuja--" + tipo;
        burbuja.innerHTML = formatear(texto);
        zonaMensajes.appendChild(burbuja);
        zonaMensajes.scrollTop = zonaMensajes.scrollHeight;
        return burbuja;
    }

    function agregarEscribiendo() {
        var indicador = document.createElement("div");
        indicador.className = "eclipse-chat-escribiendo";
        indicador.setAttribute("aria-label", "El asistente está escribiendo");
        indicador.innerHTML = "<span></span><span></span><span></span>";
        zonaMensajes.appendChild(indicador);
        zonaMensajes.scrollTop = zonaMensajes.scrollHeight;
        return indicador;
    }

    function renderSugerencias(lista) {
        zonaSugerencias.innerHTML = "";
        var opciones = Array.isArray(lista) && lista.length ? lista : SUGERENCIAS;
        opciones.forEach(function (texto) {
            var chip = document.createElement("button");
            chip.type = "button";
            chip.className = "eclipse-chat-chip";
            chip.textContent = texto;
            chip.addEventListener("click", function () {
                enviarConsulta(texto);
            });
            zonaSugerencias.appendChild(chip);
        });
    }

    function mostrarModo(modo) {
        var etiqueta = ETIQUETAS_MODO[modo];
        etiquetaModo.hidden = !etiqueta;
        if (etiqueta) {
            etiquetaModo.textContent = etiqueta;
        }
    }

    async function cargarHistorico() {
        if (cargado) {
            return;
        }
        cargado = true;
        try {
            var datos = await obtenerJson("/api/chatbot/historico");
            mostrarModo(datos.modo);
            if (datos.mensajes && datos.mensajes.length) {
                datos.mensajes.forEach(function (mensaje) {
                    agregarBurbuja(mensaje.rol === "usuario" ? "usuario" : "bot",
                        mensaje.contenido);
                });
            } else {
                agregarBurbuja("bot", BIENVENIDA);
            }
        } catch (e) {
            agregarBurbuja("bot", BIENVENIDA);
        }
        renderSugerencias(SUGERENCIAS);
    }

    async function enviarConsulta(texto) {
        var mensaje = String(texto || "").trim();
        if (!mensaje || enviando) {
            return;
        }
        agregarBurbuja("usuario", mensaje);
        entrada.value = "";
        enviando = true;
        botonEnviar.disabled = true;
        var indicador = agregarEscribiendo();

        try {
            var datos = await enviarJson("/api/chatbot/mensaje", { mensaje: mensaje });
            indicador.remove();
            agregarBurbuja("bot", datos.respuesta);
            mostrarModo(datos.modo);
            renderSugerencias(datos.sugerencias);
        } catch (error) {
            indicador.remove();
            if (error.status === 429) {
                agregarBurbuja("sistema", error.message);
                renderSugerencias(SUGERENCIAS);
            } else {
                agregarBurbuja("error",
                    "No se pudo enviar tu mensaje. Vuelve a intentarlo en unos segundos.");
            }
        } finally {
            enviando = false;
            botonEnviar.disabled = false;
        }
    }

    /* ---------- Interfaz ---------- */

    function alternar(valor) {
        abierto = typeof valor === "boolean" ? valor : !abierto;
        panel.classList.toggle("eclipse-chat-panel--abierto", abierto);
        panel.setAttribute("aria-hidden", abierto ? "false" : "true");
        fab.setAttribute("aria-expanded", abierto ? "true" : "false");
        if (abierto) {
            cargarHistorico();
            entrada.focus();
        }
    }

    fab.addEventListener("click", function () {
        alternar();
    });

    cerrar.addEventListener("click", function () {
        alternar(false);
    });

    document.addEventListener("keydown", function (evento) {
        if (evento.key === "Escape" && abierto) {
            alternar(false);
        }
    });

    formulario.addEventListener("submit", function (evento) {
        evento.preventDefault();
        enviarConsulta(entrada.value);
    });

    renderSugerencias(SUGERENCIAS);
})();
