(() => {
    "use strict";

    const form = document.querySelector("#checkin-form");
    const startButton = document.querySelector("#start-qr-scan");
    const stopButton = document.querySelector("#stop-qr-scan");
    const video = document.querySelector("#qr-camera");
    const tokenInput = document.querySelector("#token-qr");
    const status = document.querySelector("#qr-scan-status");
    const toasts = document.querySelector("#bandeja-toasts");
    let toastTimer;

    const csrf = () => {
        const token = document.querySelector('meta[name="_csrf"]')?.content || "";
        const header = document.querySelector('meta[name="_csrf_header"]')?.content || "X-CSRF-TOKEN";
        return { header, token };
    };

    function cerrarToast(nodo) {
        if (!nodo || !nodo.isConnected) return;
        nodo.classList.add("reservas-toast--leaving");
        window.setTimeout(() => nodo.remove(), 200);
    }

    function mostrarAviso(texto, tipo) {
        if (!toasts) return;
        window.clearTimeout(toastTimer);
        toasts.replaceChildren();
        const exito = tipo !== "error";
        const nodo = document.createElement("div");
        nodo.className = "reservas-toast " + (exito ? "reservas-toast--success" : "reservas-toast--error");
        nodo.setAttribute("role", exito ? "status" : "alert");
        nodo.innerHTML =
            '<span class="reservas-toast__icon" aria-hidden="true"><i class="bi ' +
            (exito ? "bi-check-circle-fill" : "bi-exclamation-triangle-fill") + '"></i></span>' +
            '<div class="reservas-toast__body">' +
            '<p class="reservas-toast__title"></p>' +
            '<p class="reservas-toast__text"></p>' +
            "</div>" +
            '<button type="button" class="reservas-toast__close" aria-label="Cerrar aviso">&times;</button>';
        nodo.querySelector(".reservas-toast__title").textContent = exito
            ? "Listo"
            : "No se pudo completar";
        nodo.querySelector(".reservas-toast__text").textContent = texto;
        nodo.querySelector(".reservas-toast__close").addEventListener("click", () => cerrarToast(nodo));
        toasts.appendChild(nodo);
        toastTimer = window.setTimeout(() => cerrarToast(nodo), exito ? 4500 : 7000);
    }

    function limpiarAvisos() {
        window.clearTimeout(toastTimer);
        if (toasts) toasts.replaceChildren();
    }

    /* Deep-link ?reserva= resalta la tarjeta de esa reserva en la bandeja. */
    const reservaFoco = new URLSearchParams(window.location.search).get("reserva");
    if (reservaFoco) {
        const tarjeta = document.getElementById("reserva-" + reservaFoco);
        if (tarjeta) {
            tarjeta.classList.add("is-focus");
            tarjeta.scrollIntoView({ block: "center" });
        }
    }

    async function enviarAccion(url, formData) {
        const { header, token } = csrf();
        const respuesta = await fetch(url, {
            method: "POST",
            credentials: "same-origin",
            headers: {
                Accept: "application/json",
                "X-Requested-With": "XMLHttpRequest",
                [header]: token
            },
            body: formData
        });
        let datos = {};
        try {
            datos = await respuesta.json();
        } catch (e) {
            datos = {};
        }
        if (!respuesta.ok || datos.ok === false) {
            throw new Error(datos.mensaje || ("HTTP " + respuesta.status));
        }
        return datos;
    }

    /* Acciones de pago: se resuelven en el panel sin navegar fuera. */
    document.querySelectorAll("form.accion-form").forEach((formulario) => {
        formulario.addEventListener("submit", async (evento) => {
            evento.preventDefault();
            limpiarAvisos();
            const boton = formulario.querySelector('button[type="submit"]');
            if (boton) boton.disabled = true;
            try {
                const resultado = await enviarAccion(formulario.action, new FormData(formulario));
                const tipo = formulario.dataset.tipo;
                const esExtension = formulario.dataset.extension === "true";
                const tarjeta = formulario.closest(".reserva-op");
                if (tarjeta) tarjeta.remove();
                const lista = document.querySelector(esExtension ? "#lista-extensiones" : "#lista-pagos");
                if (lista && !lista.querySelector(".reserva-op")) {
                    lista.innerHTML = esExtension
                        ? '<div class="empty-state"><h3>No hay ampliaciones pendientes</h3>' +
                            '<p>Los reportes de tiempo extra aparecerán aquí.</p></div>'
                        : '<div class="empty-state"><h3>No hay pagos pendientes</h3>' +
                            '<p>Las nuevas solicitudes de clientes aparecerán aquí.</p></div>';
                }
                mostrarAviso(
                    resultado.mensaje
                    || (tipo === "cancelar"
                        ? "Solicitud cancelada. Se actualizó la bandeja."
                        : "Pago validado y reserva confirmada. Se actualizó la bandeja."),
                    "ok"
                );
                const metricaPagos = esExtension
                    ? null : document.querySelector(".metrics article:first-child strong");
                if (metricaPagos) {
                    const actual = Number(metricaPagos.textContent) || 0;
                    metricaPagos.textContent = String(Math.max(0, actual - 1));
                }
            } catch (error) {
                mostrarAviso(
                    "No se pudo completar la acción. " + (error.message || "Intenta de nuevo."),
                    "error"
                );
                console.error("Acción de reserva:", error);
            } finally {
                if (boton) boton.disabled = false;
            }
        });
    });

    /* ---------- Cámara / QR ---------- */

    if (!form || !startButton || !video || !tokenInput || !status) return;

    let stream;
    let scanning = false;
    let detectorNativo = null;
    let jsQRlib = null;

    function stopCamera() {
        scanning = false;
        if (stream) {
            stream.getTracks().forEach((track) => track.stop());
            stream = undefined;
        }
        video.srcObject = null;
        video.hidden = true;
        if (startButton) startButton.disabled = false;
        if (stopButton) stopButton.hidden = true;
    }

    function leerCanvas() {
        const canvas = document.createElement("canvas");
        canvas.width = video.videoWidth;
        canvas.height = video.videoHeight;
        const contexto = canvas.getContext("2d", { willReadFrequently: true });
        if (!contexto || !canvas.width || !canvas.height) return null;
        contexto.drawImage(video, 0, 0, canvas.width, canvas.height);
        return contexto.getImageData(0, 0, canvas.width, canvas.height);
    }

    async function detectar() {
        if (detectorNativo) {
            const codes = await detectorNativo.detect(video);
            if (codes.length && codes[0].rawValue) return codes[0].rawValue.trim();
            return null;
        }
        if (jsQRlib) {
            const imagen = leerCanvas();
            if (!imagen) return null;
            const resultado = jsQRlib(imagen.data, imagen.width, imagen.height);
            return resultado?.data ? String(resultado.data).trim() : null;
        }
        return null;
    }

    async function scanFrame() {
        if (!scanning) return;
        try {
            const token = await detectar();
            if (token) {
                tokenInput.value = token;
                status.textContent = "Código leído. Validando check-in…";
                stopCamera();
                form.requestSubmit();
                return;
            }
        } catch (error) {
            status.textContent = "No se pudo leer el QR. Escribe el token manualmente.";
            console.error("Error al leer el QR de check-in:", error);
            stopCamera();
            return;
        }
        window.requestAnimationFrame(() => scanFrame());
    }

    async function cargarJsQR() {
        if (jsQRlib) return jsQRlib;
        await new Promise((resolve, reject) => {
            const script = document.createElement("script");
            script.src = "https://cdn.jsdelivr.net/npm/jsqr@1.4.0/dist/jsQR.min.js";
            script.onload = resolve;
            script.onerror = reject;
            document.head.appendChild(script);
        });
        jsQRlib = window.jsQR;
        return jsQRlib;
    }

    async function prepararDetector() {
        if ("BarcodeDetector" in window) {
            try {
                const formats = await window.BarcodeDetector.getSupportedFormats();
                if (formats.includes("qr_code")) {
                    detectorNativo = new window.BarcodeDetector({ formats: ["qr_code"] });
                    return true;
                }
            } catch (error) {
                console.warn("BarcodeDetector no disponible:", error);
            }
        }
        try {
            await cargarJsQR();
            return true;
        } catch (error) {
            console.warn("jsQR no se pudo cargar:", error);
            return false;
        }
    }

    async function abrirCamara() {
        if (!navigator.mediaDevices?.getUserMedia) {
            status.textContent = "Este navegador no permite usar la cámara. Escribe el token manualmente.";
            return;
        }
        limpiarAvisos();
        status.textContent = "Solicitando permiso de cámara…";
        startButton.disabled = true;
        try {
            const listo = await prepararDetector();
            if (!listo) {
                status.textContent = "No hay lector QR disponible. Escribe el token manualmente.";
                startButton.disabled = false;
                return;
            }
            stream = await navigator.mediaDevices.getUserMedia({
                video: { facingMode: { ideal: "environment" }, width: { ideal: 1280 } },
                audio: false
            });
            video.srcObject = stream;
            video.hidden = false;
            if (stopButton) stopButton.hidden = false;
            status.textContent = "Permiso concedido. Apunta la cámara al código QR del huésped.";
            await video.play();
            scanning = true;
            scanFrame();
        } catch (error) {
            const denegado = error && (error.name === "NotAllowedError" || error.name === "PermissionDeniedError");
            status.textContent = denegado
                ? "Permiso de cámara denegado. Actívalo en el navegador o escribe el token manualmente."
                : "No se pudo abrir la cámara. Revisa los permisos o escribe el token manualmente.";
            console.error("Error al iniciar el escáner QR:", error);
            stopCamera();
        }
    }

    startButton.addEventListener("click", abrirCamara);
    if (stopButton) {
        stopButton.addEventListener("click", () => {
            stopCamera();
            status.textContent = "Cámara detenida. Puedes escanear de nuevo o escribir el token.";
        });
    }

    form.addEventListener("submit", async (evento) => {
        evento.preventDefault();
        limpiarAvisos();
        const boton = form.querySelector('button[type="submit"]');
        if (boton) boton.disabled = true;
        if (status) status.textContent = "Validando check-in…";
        try {
            const resultado = await enviarAccion(form.action, new FormData(form));
            stopCamera();
            tokenInput.value = "";
            mostrarAviso(resultado.mensaje || "Check-in validado. La suite queda registrada en el panel.", "ok");
            if (status) status.textContent = "Check-in registrado correctamente.";
            const metricaCheckin = document.querySelectorAll(".metrics article")[1]?.querySelector("strong");
            if (metricaCheckin) {
                const actual = Number(metricaCheckin.textContent) || 0;
                metricaCheckin.textContent = String(Math.max(0, actual - 1));
            }
        } catch (error) {
            const texto = error.message || "No se pudo validar el check-in.";
            if (status) status.textContent = texto;
            mostrarAviso(texto, "error");
            console.error("Check-in QR:", error);
        } finally {
            if (boton) boton.disabled = false;
        }
    });

    window.addEventListener("pagehide", stopCamera);
})();
