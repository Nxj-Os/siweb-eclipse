(() => {
    const form = document.querySelector("#hold-payment-form");
    if (!form) return;

    const radios = [...form.querySelectorAll("input[name='metodoPago']")];
    const button = form.querySelector("#submit-payment");
    const formError = form.querySelector("#payment-form-error");
    const expiration = Date.parse(form.dataset.expira);
    const expirationValida = Number.isFinite(expiration);
    const paneles = {
        TARJETA: form.querySelector("#card-details"),
        YAPE: form.querySelector("#yape-details"),
        EFECTIVO: form.querySelector("#cash-details")
    };
    const longitudesTarjeta = {
        Visa: [16],
        Mastercard: [16],
        "American Express": [15],
        Discover: [16, 19],
        "Diners Club": [14],
        JCB: [16, 17, 18, 19]
    };
    const claveTarjetasGuardadas = "eclipse.tarjetas-guardadas";
    let tarjetasGuardadas = [];
    let tarjetaGuardadaElegida = null;

    function actualizarBorde(input, estado) {
        const contenedor = input.closest(".phone-input");
        if (contenedor) {
            contenedor.classList.toggle("is-invalid", estado === "invalid");
            contenedor.classList.toggle("is-valid", estado === "valid");
        }
        const etiquetaEfectivo = input.closest(".cash-confirmation");
        if (etiquetaEfectivo) {
            etiquetaEfectivo.classList.toggle("is-invalid", estado === "invalid");
            etiquetaEfectivo.classList.toggle("is-valid", estado === "valid");
        }
    }

    function mostrarError(id, mensaje) {
        const salida = form.querySelector(`#${id}`);
        salida.textContent = mensaje;
        salida.classList.remove("field-success");
        salida.hidden = false;
        const input = form.querySelector(`#${id.replace(/-error$/, "")}`);
        input?.setAttribute("aria-invalid", "true");
        if (input) actualizarBorde(input, "invalid");
    }

    function limpiarError(id) {
        const salida = form.querySelector(`#${id}`);
        salida.textContent = "";
        salida.classList.remove("field-success");
        salida.hidden = true;
        const input = form.querySelector(`#${id.replace(/-error$/, "")}`);
        input?.removeAttribute("aria-invalid");
        if (input) actualizarBorde(input, "");
    }

    function marcarValido(id, mensaje = "Formato válido.") {
        const salida = form.querySelector(`#${id}`);
        salida.textContent = mensaje;
        salida.classList.add("field-success");
        salida.hidden = false;
        const input = form.querySelector(`#${id.replace(/-error$/, "")}`);
        input.setAttribute("aria-invalid", "false");
        actualizarBorde(input, "valid");
    }

    function actualizarEstadoCampo(id, validar, forzar = false, mensajeValido) {
        const input = form.querySelector(`#${id.replace(/-error$/, "")}`);
        if (forzar) input.dataset.tocado = "true";
        if (input.dataset.tocado !== "true") {
            limpiarError(id);
            return true;
        }
        const errorEntrada = input.dataset.errorEntrada;
        const error = errorEntrada || validar();
        if (error) {
            mostrarError(id, error);
            return false;
        }
        marcarValido(id, mensajeValido);
        return true;
    }

    function detectarMarca(numero) {
        if (/^4/.test(numero)) return "Visa";
        const prefijoDos = Number(numero.slice(0, 2));
        const prefijoCuatro = Number(numero.slice(0, 4));
        const prefijoTres = Number(numero.slice(0, 3));
        const prefijoSeis = Number(numero.slice(0, 6));
        if ((prefijoDos >= 51 && prefijoDos <= 55)
            || (prefijoCuatro >= 2221 && prefijoCuatro <= 2720)) {
            return "Mastercard";
        }
        if (/^3[47]/.test(numero)) return "American Express";
        if (/^(6011|65)/.test(numero) || (prefijoTres >= 644 && prefijoTres <= 649)
            || (prefijoSeis >= 622126 && prefijoSeis <= 622925)) return "Discover";
        if ((prefijoTres >= 300 && prefijoTres <= 305)
            || /^3[689]/.test(numero)) return "Diners Club";
        if (prefijoCuatro >= 3528 && prefijoCuatro <= 3589) return "JCB";
        return numero.length >= 13 ? "Otra tarjeta" : "";
    }

    function maximoTarjeta(marca) {
        const longitudes = longitudesTarjeta[marca];
        return longitudes ? longitudes[longitudes.length - 1] : 19;
    }

    function numeroFormateado(numero, marca) {
        const grupos = marca === "American Express" ? [4, 6, 5]
            : marca === "Diners Club" ? [4, 6, 4]
                : [4, 4, 4, 4, 3];
        let posicion = 0;
        const partes = [];
        for (const tamano of grupos) {
            if (posicion >= numero.length) break;
            partes.push(numero.slice(posicion, posicion + tamano));
            posicion += tamano;
        }
        return partes.join(" ");
    }

    function actualizarMarca() {
        const input = form.querySelector("#card-number");
        const original = input.value;
        let numero = original.replace(/\D/g, "");
        let marca = detectarMarca(numero);
        const maximo = maximoTarjeta(marca);
        numero = numero.slice(0, maximo);
        marca = detectarMarca(numero);
        input.maxLength = maximo + Math.ceil(maximo / 4) - 1;
        input.value = numeroFormateado(numero, marca);
        input.dataset.tocado = "true";
        input.dataset.errorEntrada = /[^0-9 ]/.test(original)
            ? "Solo se permiten números; se quitaron letras o símbolos."
            : "";
        const longitudes = longitudesTarjeta[marca];
        form.querySelector("#card-brand").textContent = marca
            ? `Tarjeta detectada: ${marca}${longitudes ? ` · ${longitudes.join(", ")} dígitos` : ""}`
            : "Ingresa el número para detectar la marca";
        actualizarEstadoCampo("card-number-error", validarNumeroTarjeta);
    }

    function formatearVencimiento() {
        const input = form.querySelector("#card-expiry");
        const original = input.value;
        const digitos = original.replace(/\D/g, "").slice(0, 4);
        input.value = digitos.length > 2
            ? `${digitos.slice(0, 2)}/${digitos.slice(2)}`
            : digitos;
        input.dataset.tocado = "true";
        input.dataset.errorEntrada = /[^0-9/]/.test(original)
            ? "Usa solo números para el vencimiento."
            : "";
        actualizarEstadoCampo("card-expiry-error", validarVencimiento);
    }

    function limitarDigitos(selector, cantidad, errorId, validar, mensajeInvalidos) {
        const input = form.querySelector(selector);
        const original = input.value;
        input.value = original.replace(/\D/g, "").slice(0, cantidad);
        input.dataset.tocado = "true";
        input.dataset.errorEntrada = /\D/.test(original) ? mensajeInvalidos : "";
        actualizarEstadoCampo(errorId, validar);
    }

    function limpiarNombreTitular() {
        const input = form.querySelector("#cardholder");
        const original = input.value;
        input.value = input.value
            .replace(/[^A-Za-zÁÉÍÓÚÜÑáéíóúüñ '-]/g, "")
            .slice(0, 60);
        input.dataset.tocado = "true";
        input.dataset.errorEntrada = /[^A-Za-zÁÉÍÓÚÜÑáéíóúüñ '-]/.test(original)
            ? "Usa solo letras, espacios, apóstrofes o guiones."
            : "";
        actualizarEstadoCampo("cardholder-error", validarNombreTitular);
    }

    function alternarVisibilidadCvv() {
        const cvv = form.querySelector("#card-cvv");
        const boton = form.querySelector("#toggle-cvv");
        const mostrar = cvv.type === "password";
        cvv.type = mostrar ? "text" : "password";
        boton.textContent = mostrar ? "Ocultar" : "Mostrar";
        boton.setAttribute("aria-pressed", String(mostrar));
    }

    function cargarTarjetasGuardadas() {
        try {
            const contenido = window.localStorage.getItem(claveTarjetasGuardadas);
            if (!contenido) return [];
            const tarjetas = JSON.parse(contenido);
            if (!Array.isArray(tarjetas)) {
                throw new Error("El formato guardado no es válido.");
            }
            const marcasConocidas = [...Object.keys(longitudesTarjeta), "Otra tarjeta"];
            return tarjetas.filter((tarjeta) => tarjeta
                && marcasConocidas.includes(tarjeta.marca)
                && /^\d{4}$/.test(tarjeta.ultimos4))
                .map((tarjeta) => ({
                    nombre: typeof tarjeta.nombre === "string"
                        && /^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ '-]{3,60}$/.test(tarjeta.nombre)
                        ? tarjeta.nombre : "Titular",
                    marca: tarjeta.marca,
                    ultimos4: tarjeta.ultimos4
                }))
                .slice(0, 3);
        } catch {
            mostrarError(
                "saved-cards-error",
                "No se pudieron leer las tarjetas guardadas en este dispositivo."
            );
            return [];
        }
    }

    function renderizarTarjetasGuardadas() {
        const area = form.querySelector("#saved-cards-area");
        const lista = form.querySelector("#saved-cards-list");
        lista.replaceChildren();
        tarjetasGuardadas.forEach((tarjeta) => {
            const fila = document.createElement("div");
            fila.className = "saved-card-history-item";
            const opcion = document.createElement("button");
            opcion.type = "button";
            opcion.className = "saved-card-option";
            opcion.textContent = `${tarjeta.nombre} · ${tarjeta.marca} ···· ${tarjeta.ultimos4}`;
            opcion.setAttribute("aria-pressed", String(tarjetaGuardadaElegida === tarjeta));
            opcion.dataset.marca = tarjeta.marca;
            opcion.dataset.ultimos4 = tarjeta.ultimos4;
            opcion.addEventListener("click", () => seleccionarTarjetaGuardada(tarjeta));
            const quitar = document.createElement("button");
            quitar.type = "button";
            quitar.className = "saved-card-delete";
            quitar.textContent = "Quitar";
            quitar.setAttribute("aria-label", `Quitar ${tarjeta.nombre}, ${tarjeta.marca} terminada en ${tarjeta.ultimos4}`);
            quitar.addEventListener("click", () => eliminarTarjetaGuardada(tarjeta));
            fila.append(opcion, quitar);
            lista.append(fila);
        });
        area.hidden = tarjetasGuardadas.length === 0;
    }

    function seleccionarTarjetaGuardada(tarjeta) {
        tarjetaGuardadaElegida = tarjeta;
        form.querySelector("#card-entry-fields").hidden = true;
        const resumen = form.querySelector("#saved-card-selection");
        resumen.textContent = `Seleccionada: ${tarjeta.nombre} · ${tarjeta.marca} ···· ${tarjeta.ultimos4}`;
        resumen.hidden = false;
        form.querySelectorAll(".saved-card-option").forEach((opcion) => {
            const seleccionada = opcion.dataset.marca === tarjeta.marca
                && opcion.dataset.ultimos4 === tarjeta.ultimos4;
            opcion.setAttribute("aria-pressed", String(seleccionada));
        });
    }

    function ingresarOtraTarjeta() {
        tarjetaGuardadaElegida = null;
        form.querySelector("#card-entry-fields").hidden = false;
        form.querySelector("#saved-card-selection").hidden = true;
        form.querySelectorAll(".saved-card-option")
            .forEach((opcion) => opcion.setAttribute("aria-pressed", "false"));
    }

    function eliminarTarjetaGuardada(tarjeta) {
        const restantes = tarjetasGuardadas.filter((guardada) =>
            guardada.marca !== tarjeta.marca || guardada.ultimos4 !== tarjeta.ultimos4);
        try {
            window.localStorage.setItem(claveTarjetasGuardadas, JSON.stringify(restantes));
            tarjetasGuardadas = restantes;
            if (tarjetaGuardadaElegida
                    && tarjetaGuardadaElegida.marca === tarjeta.marca
                    && tarjetaGuardadaElegida.ultimos4 === tarjeta.ultimos4) {
                ingresarOtraTarjeta();
            }
            renderizarTarjetasGuardadas();
            limpiarError("saved-cards-error");
        } catch {
            mostrarError("saved-cards-error", "No se pudo quitar la tarjeta guardada.");
        }
    }

    function guardarTarjetaEnDispositivo() {
        const numero = form.querySelector("#card-number").value.replace(/\D/g, "");
        const tarjeta = {
            nombre: form.querySelector("#cardholder").value.trim(),
            marca: detectarMarca(numero),
            ultimos4: numero.slice(-4)
        };
        if (tarjetasGuardadas.some((guardada) =>
            guardada.marca === tarjeta.marca && guardada.ultimos4 === tarjeta.ultimos4)) {
            mostrarError(
                "remember-card-error",
                "Ya guardaste una tarjeta de esa marca con esos últimos cuatro dígitos."
            );
            return false;
        }
        if (tarjetasGuardadas.length >= 3) {
            mostrarError(
                "remember-card-error",
                "Ya hay 3 tarjetas guardadas. Quita una antes de agregar otra."
            );
            return false;
        }
        const otrasTarjetas = tarjetasGuardadas.filter((guardada) =>
            guardada.marca !== tarjeta.marca || guardada.ultimos4 !== tarjeta.ultimos4);
        try {
            window.localStorage.setItem(
                claveTarjetasGuardadas,
                JSON.stringify([tarjeta, ...otrasTarjetas])
            );
            tarjetasGuardadas = [tarjeta, ...otrasTarjetas];
            renderizarTarjetasGuardadas();
            limpiarError("remember-card-error");
            return true;
        } catch {
            mostrarError(
                "remember-card-error",
                "No se pudo guardar esta tarjeta en el dispositivo."
            );
            return false;
        }
    }

    function seleccionarMetodo() {
        const seleccionado = radios.find((radio) => radio.checked);
        const metodo = seleccionado?.value;

        Object.entries(paneles).forEach(([nombre, panel]) => {
            if (!panel) return;
            const activo = nombre === metodo;
            panel.hidden = !activo;
            panel.disabled = !activo;
        });

        button.disabled = !metodo || !expirationValida || Date.now() >= expiration;
        button.textContent = ({
            TARJETA: "Avisar a recepción para verificar",
            YAPE: "Reportar pago Yape",
            EFECTIVO: "Avisar que pagaré en recepción"
        })[metodo] || "Elige un método";
        formError.hidden = true;
        formError.textContent = "";
    }

    function validarNombreTitular() {
        const titular = form.querySelector("#cardholder");
        const nombre = titular.value.trim();
        if (!nombre) return "Escribe el nombre del titular.";
        if (nombre.length < 3) return "El nombre debe tener al menos 3 letras.";
        if (!/^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ '-]{3,60}$/.test(nombre)) {
            return "Revisa el nombre; usa solo letras y espacios.";
        }
        return "";
    }

    function validarNumeroTarjeta() {
        const digits = form.querySelector("#card-number").value.replace(/\D/g, "");
        if (!digits) return "Ingresa el número de la tarjeta.";
        const marca = detectarMarca(digits);
        const longitudesPermitidas = longitudesTarjeta[marca];
        const longitudValida = longitudesPermitidas
            ? longitudesPermitidas.includes(digits.length)
            : digits.length >= 13 && digits.length <= 19;
        if (!longitudValida) {
            if (longitudesPermitidas) {
                const siguienteLongitud = longitudesPermitidas.find((longitud) => longitud > digits.length);
                if (siguienteLongitud) {
                    return `Faltan ${siguienteLongitud - digits.length} dígitos para ${marca}.`;
                }
                return `${marca} debe tener ${longitudesPermitidas.join(" o ")} dígitos.`;
            }
            if (digits.length < 13) return `Faltan ${13 - digits.length} dígitos como mínimo.`;
            return "El número supera la longitud permitida.";
        }
        return "";
    }

    function validarVencimiento() {
        const value = form.querySelector("#card-expiry").value.trim();
        if (!value) return "Ingresa el vencimiento en formato MM/AA.";
        const matchVencimiento = /^(\d{2})\/(\d{2})$/.exec(value);
        if (!matchVencimiento) return "Completa el mes y el año como MM/AA.";
        const mes = matchVencimiento ? Number(matchVencimiento[1]) : 0;
        const anio = matchVencimiento ? 2000 + Number(matchVencimiento[2]) : 0;
        const ahora = new Date();
        if (mes < 1 || mes > 12) return "El mes debe estar entre 01 y 12.";
        if (anio < ahora.getFullYear()
            || (anio === ahora.getFullYear() && mes < ahora.getMonth() + 1)) {
            return "La tarjeta está vencida; revisa MM/AA.";
        }
        return "";
    }

    function validarCvv() {
        const cvv = form.querySelector("#card-cvv").value;
        if (!cvv) return "Ingresa el CVV.";
        const marca = detectarMarca(form.querySelector("#card-number").value.replace(/\D/g, ""));
        const cantidadEsperada = marca === "American Express" ? 4 : 3;
        if (cvv.length < cantidadEsperada) {
            return `Falta${cantidadEsperada - cvv.length === 1 ? "" : "n"} `
                + `${cantidadEsperada - cvv.length} dígito${cantidadEsperada - cvv.length === 1 ? "" : "s"}.`;
        }
        if (cvv.length > cantidadEsperada) {
            return `Este tipo de tarjeta usa ${cantidadEsperada} dígitos de CVV.`;
        }
        return "";
    }

    function validarTelefonoYape() {
        const telefono = form.querySelector("#yape-phone").value.trim();
        if (!telefono) return "Ingresa el celular asociado a Yape.";
        if (telefono.length < 9) return `Faltan ${9 - telefono.length} dígitos del celular.`;
        if (!/^9\d{8}$/.test(telefono)) return "El celular peruano debe empezar con 9.";
        return "";
    }

    function validarReferenciaYape() {
        const referencia = form.querySelector("#yape-reference").value.trim();
        if (!referencia) return "Ingresa el código de aprobación.";
        if (referencia.length < 6) return `Faltan ${6 - referencia.length} dígitos.`;
        return "";
    }

    function validarTarjeta() {
        if (tarjetaGuardadaElegida) return true;
        const titularValido = actualizarEstadoCampo(
            "cardholder-error", validarNombreTitular, true);
        const numeroValido = actualizarEstadoCampo(
            "card-number-error", validarNumeroTarjeta, true);
        const vencimientoValido = actualizarEstadoCampo(
            "card-expiry-error", validarVencimiento, true);
        const cvvValido = actualizarEstadoCampo(
            "card-cvv-error", validarCvv, true);
        return titularValido && numeroValido && vencimientoValido && cvvValido;
    }

    function validarYape() {
        const telefonoValido = actualizarEstadoCampo(
            "yape-phone-error", validarTelefonoYape, true);
        const referenciaValida = actualizarEstadoCampo(
            "yape-reference-error", validarReferenciaYape, true);
        return telefonoValido && referenciaValida;
    }

    function validarConfirmacionEfectivo(forzar = false) {
        const confirmado = form.querySelector("#cash-confirmed").checked;
        return actualizarEstadoCampo(
            "cash-confirmed-error",
            () => confirmado ? "" : "Marca la casilla para confirmar que pagarás en recepción.",
            forzar,
            "Confirmación registrada."
        );
    }

    radios.forEach((radio) => radio.addEventListener("change", seleccionarMetodo));
    form.querySelector("#card-number")?.addEventListener("input", actualizarMarca);
    form.querySelector("#card-expiry")?.addEventListener("input", formatearVencimiento);
    form.querySelector("#cardholder")?.addEventListener("input", limpiarNombreTitular);
    form.querySelector("#card-cvv")?.addEventListener("input", () => limitarDigitos(
        "#card-cvv", 4, "card-cvv-error", validarCvv,
        "El CVV solo admite números; se quitaron letras o símbolos."));
    form.querySelector("#yape-phone")?.addEventListener("input", () => limitarDigitos(
        "#yape-phone", 9, "yape-phone-error", validarTelefonoYape,
        "El celular solo admite números; se quitaron letras o símbolos."));
    form.querySelector("#yape-reference")?.addEventListener("input", () => limitarDigitos(
        "#yape-reference", 6, "yape-reference-error", validarReferenciaYape,
        "El código solo admite números; se quitaron letras o símbolos."));
    form.querySelector("#cash-confirmed")?.addEventListener("change", (event) => {
        event.currentTarget.dataset.tocado = "true";
        validarConfirmacionEfectivo();
    });
    [
        ["#cardholder", "cardholder-error", validarNombreTitular],
        ["#card-number", "card-number-error", validarNumeroTarjeta],
        ["#card-expiry", "card-expiry-error", validarVencimiento],
        ["#card-cvv", "card-cvv-error", validarCvv],
        ["#yape-phone", "yape-phone-error", validarTelefonoYape],
        ["#yape-reference", "yape-reference-error", validarReferenciaYape]
    ].forEach(([selector, errorId, validar]) => {
        form.querySelector(selector)?.addEventListener("blur", (event) => {
            event.currentTarget.dataset.tocado = "true";
            actualizarEstadoCampo(errorId, validar);
        });
    });
    form.querySelector("#toggle-cvv")?.addEventListener("click", alternarVisibilidadCvv);
    tarjetasGuardadas = cargarTarjetasGuardadas();
    renderizarTarjetasGuardadas();
    form.querySelector("#new-card-button")?.addEventListener("click", ingresarOtraTarjeta);
    seleccionarMetodo();

    form.addEventListener("submit", (event) => {
        event.preventDefault();
        const seleccionado = radios.find((radio) => radio.checked);
        if (!seleccionado) {
            formError.textContent = "Selecciona un método de pago para continuar.";
            formError.hidden = false;
            return;
        }
        if (!expirationValida || Date.now() >= expiration) {
            formError.textContent = "El tiempo para pagar venció. La habitación quedó disponible nuevamente.";
            formError.hidden = false;
            button.disabled = true;
            return;
        }

        let valido = false;
        if (seleccionado.value === "TARJETA") {
            valido = validarTarjeta();
        } else if (seleccionado.value === "YAPE") {
            valido = validarYape();
        } else if (seleccionado.value === "EFECTIVO") {
            valido = validarConfirmacionEfectivo(true);
        }

        if (!valido) {
            form.querySelector("[aria-invalid='true']")?.focus();
            return;
        }

        if (seleccionado.value === "TARJETA"
                && !tarjetaGuardadaElegida
                && form.querySelector("#remember-card").checked
                && !guardarTarjetaEnDispositivo()) {
            return;
        }

        form.querySelectorAll("#cardholder, #card-number, #card-expiry, #card-cvv, #yape-phone")
            .forEach((input) => {
                input.value = "";
            });
        button.disabled = true;
        button.textContent = "Enviando solicitud a recepción…";
        HTMLFormElement.prototype.submit.call(form);
    });

    if (!expirationValida) {
        button.disabled = true;
        formError.textContent = "No se pudo validar el tiempo de retención. Recarga la página.";
        formError.hidden = false;
    }
})();
