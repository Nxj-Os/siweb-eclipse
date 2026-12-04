const loginForm = document.querySelector("#login-form");
const loginMessage = document.querySelector("#login-message");
const loginSubmit = document.querySelector("#login-submit");
const registerForm = document.querySelector("#register-form");
const registerMessage = document.querySelector("#register-message");
const registerSubmit = document.querySelector("#register-submit");
let csrfTokenPromise;

function limpiarErrores(form) {
    if (!form) return;
    form.querySelectorAll(".field-error").forEach((el) => {
        const input = [...form.elements].find((candidate) =>
            (candidate.getAttribute("aria-describedby") || "").split(/\s+/).includes(el.id));
        if (input) {
            const ids = (input.getAttribute("aria-describedby") || "")
                .split(/\s+/).filter((id) => id && id !== el.id);
            input.setAttribute("aria-describedby", ids.join(" "));
        }
        el.remove();
    });
    form.querySelectorAll(".input-error").forEach((el) => {
        el.classList.remove("input-error");
        el.removeAttribute("aria-invalid");
    });
    form.querySelectorAll(".field-feedback[data-state='error']").forEach((el) => {
        el.textContent = "";
        el.removeAttribute("data-state");
    });
}

function mostrarErroresPorCampo(form, detalles) {
    if (!form || !detalles) return 0;
    const alias = {
        username: "identity",
        correoElectronico: "identity",
        paisTelefono: "telefonoPrefijo",
        documentoValidoParaTipo: "numDocumento"
    };
    let cantidad = 0;
    Object.entries(detalles).forEach(([campo, mensaje]) => {
        const input = [...form.elements].find((candidate) =>
            candidate.name === campo || candidate.id === campo)
            || [...form.elements].find((candidate) =>
                candidate.name === alias[campo] || candidate.id === alias[campo]);
        if (!input) return;

        cantidad++;
        input.classList.add("input-error");
        input.classList.remove("input-success");
        input.setAttribute("aria-invalid", "true");
        const feedback = input.id ? document.getElementById(`${input.id}-feedback`) : null;
        if (feedback && form.contains(feedback)) {
            feedback.textContent = mensaje;
            feedback.dataset.state = "error";
            return;
        }

        const error = document.createElement("small");
        error.className = "field-error";
        error.id = `server-error-${input.id || input.name}`;
        error.setAttribute("role", "alert");
        error.textContent = mensaje;
        const describedBy = new Set((input.getAttribute("aria-describedby") || "")
            .split(/\s+/).filter(Boolean));
        describedBy.add(error.id);
        input.setAttribute("aria-describedby", [...describedBy].join(" "));
        input.insertAdjacentElement("afterend", error);
    });
    return cantidad;
}

function mostrarMensaje(elemento, mensaje, estado) {
    if (!elemento) return;
    elemento.textContent = mensaje;
    elemento.dataset.state = estado || "";
    elemento.setAttribute("role", estado === "error" ? "alert" : "status");
    elemento.setAttribute("aria-live", estado === "error" ? "assertive" : "polite");
}

function borrarMensaje(elemento) {
    mostrarMensaje(elemento, "", "");
}

async function sendJson(url, payload) {
    if (!csrfTokenPromise) {
        csrfTokenPromise = fetch("/api/auth/csrf", {
            method: "GET",
            credentials: "same-origin",
            cache: "no-store"
        }).then(async (response) => {
            if (!response.ok) {
                throw new Error("No se pudo preparar la protección de seguridad. Recarga la página.");
            }
            const csrf = await response.json();
            return csrf.token;
        }).catch((error) => {
            csrfTokenPromise = null;
            throw error;
        });
    }
    const csrfToken = await csrfTokenPromise;
    const response = await fetch(url, {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
            "X-XSRF-TOKEN": csrfToken
        },
        credentials: "same-origin",
        body: JSON.stringify(payload)
    });
    let result = {};
    try {
        result = await response.json();
    } catch (e) {
        result = {};
    }

    if (!response.ok) {
        const err = new Error(result.mensaje || result.error || "No se pudo completar la solicitud.");
        err.detalles = result.detalles || null;
        err.status = response.status;
        err.code = result.error || "";
        throw err;
    }
    return result;
}

function redirigirTrasLogin(rol) {
    // El inicio real es la portada `/`; el catálogo de suites vive en `/catalogo`.
    const destinos = {
        CLIENTE: "/",
        ADMIN: "/empleado",
        RECEPCION: "/empleado/recepcion",
        LIMPIEZA: "/empleado/limpieza",
        ROOMSERVICE: "/empleado/roomservice"
    };
    window.location.assign(destinos[rol] || "/login?tipo=empleado");
}

if (loginForm) {
    loginForm.querySelectorAll("[data-toggle-password]").forEach((button) => {
        button.addEventListener("click", () => {
            const input = loginForm.elements[button.dataset.togglePassword];
            const mostrar = input.type === "password";
            input.type = mostrar ? "text" : "password";
            button.classList.toggle("is-visible", mostrar);
            button.setAttribute("aria-pressed", String(mostrar));
            button.setAttribute("aria-label", `${mostrar ? "Ocultar" : "Mostrar"} contraseña`);
        });
    });

    loginForm.querySelectorAll("input").forEach((input) => {
        input.addEventListener("input", () => {
            if (loginMessage?.dataset.state === "error") {
                limpiarErrores(loginForm);
                borrarMensaje(loginMessage);
            }
        });
    });

    loginForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        limpiarErrores(loginForm);
        borrarMensaje(loginMessage);

        const formData = new FormData(loginForm);
        const esCliente = document.body.dataset.tipo === "cliente";
        const identity = String(formData.get("identity") || "").trim();
        const password = String(formData.get("password") || "");
        const errores = {};

        if (esCliente) {
            const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
            if (!identity) {
                errores.identity = "Ingresa tu correo electrónico.";
            } else if (!emailRegex.test(identity)) {
                errores.identity = "Revisa el formato del correo electrónico.";
            }
        } else {
            if (!identity) {
                errores.identity = "Ingresa tu usuario.";
            } else if (identity.length < 3) {
                errores.identity = "El usuario debe tener al menos 3 caracteres.";
            }
        }

        if (!password) {
            errores.password = "Ingresa tu contraseña.";
        } else if (password.length < 8) {
            errores.password = "La contraseña debe tener al menos 8 caracteres.";
        }
        if (Object.keys(errores).length) {
            const cantidad = mostrarErroresPorCampo(loginForm, errores);
            mostrarMensaje(loginMessage,
                `No se pudo iniciar sesión. Corrige ${cantidad} campo${cantidad === 1 ? "" : "s"} señalado${cantidad === 1 ? "" : "s"}.`,
                "error");
            loginForm.querySelector(".input-error")?.focus();
            return;
        }

        mostrarMensaje(loginMessage, "Verificando tus credenciales…", "pending");
        loginSubmit.disabled = true;
        loginSubmit.setAttribute("aria-busy", "true");
        loginSubmit.classList.add("is-loading");

        const payload = {
            password: password,
            ...(esCliente
                ? { correoElectronico: identity }
                : { username: identity })
        };

        try {
            const endpoint = esCliente ? "/api/auth/client/login" : "/api/auth/login";
            const result = await sendJson(endpoint, payload);

            loginMessage.textContent = "Redirigiendo...";
            loginMessage.dataset.state = "success";
            loginForm.reset();
            redirigirTrasLogin(result.rol);
        } catch (error) {
            if (error.detalles) {
                const cantidad = mostrarErroresPorCampo(loginForm, error.detalles);
                mostrarMensaje(loginMessage,
                    `No se pudo iniciar sesión. Corrige ${cantidad} campo${cantidad === 1 ? "" : "s"} indicado${cantidad === 1 ? "" : "s"}.`,
                    "error");
                loginForm.querySelector(".input-error")?.focus();
            } else {
                const mensaje = error.status === 401
                    ? "El usuario o correo y la contraseña no coinciden. Verifica los datos e inténtalo nuevamente."
                    : error.status === 403
                        ? "No se pudo validar la solicitud de acceso. Recarga la página e inténtalo nuevamente."
                        : error.status === 429
                            ? error.message || "Demasiados intentos. Espera antes de volver a intentarlo."
                        : error.status >= 500
                            ? "El servicio de acceso no está disponible en este momento. Inténtalo más tarde."
                            : error.status
                                ? error.message || "No se pudo completar el inicio de sesión."
                                : "No se pudo conectar con el servicio de acceso. Revisa tu conexión e inténtalo nuevamente.";
                mostrarMensaje(loginMessage, mensaje, "error");
            }
        } finally {
            loginSubmit.disabled = false;
            loginSubmit.setAttribute("aria-busy", "false");
            loginSubmit.classList.remove("is-loading");
        }
    });
}

if (registerForm) {
    const domainsAllowed = new Set(
        String(document.body.dataset.dominiosPermitidos || "gmail.com,hotmail.com,outlook.com,yahoo.com")
            .split(",")
            .map((domain) => domain.trim().toLowerCase())
            .filter(Boolean)
    );
    const disposableDomains = new Set([
        "10minutemail.com",
        "dispostable.com",
        "guerrillamail.com",
        "mailinator.com",
        "tempmail.com",
        "yopmail.com"
    ]);
    const commonPasswords = new Set([
        "123456", "12345678", "123456789", "1234567890", "abc123", "admin",
        "admin123", "changeme", "iloveyou", "letmein", "password", "password1",
        "qwerty", "qwerty123", "welcome", "welcome1", "zaq12wsx"
    ]);
    const reglasTelefono = {
        AR: { longitudes: [10, 11, 12, 13] },
        BO: { longitudes: [8] },
        BR: { longitudes: [10, 11] },
        CA: { longitudes: [10] },
        CL: { longitudes: [9] },
        CO: { longitudes: [10] },
        CR: { longitudes: [8] },
        CU: { longitudes: [8] },
        DO: { longitudes: [10] },
        EC: { longitudes: [8, 9] },
        ES: { longitudes: [9] },
        GT: { longitudes: [8] },
        HN: { longitudes: [8] },
        MX: { longitudes: [10] },
        NI: { longitudes: [8] },
        PA: { longitudes: [8] },
        PE: { longitudes: [9], iniciaCon: "9" },
        PY: { longitudes: [9] },
        SV: { longitudes: [8] },
        US: { longitudes: [10] },
        UY: { longitudes: [8] },
        VE: { longitudes: [10] }
    };
    const pendingChecks = new Map();
    const availabilitySequence = new Map();
    const availabilityState = new Map();
    const steps = [...registerForm.querySelectorAll("[data-step]")];
    steps.forEach((step) => {
        step.tabIndex = -1;
    });
    const progressItems = [...document.querySelectorAll("[data-registration-step]")];
    const progressBar = document.querySelector("#registration-progress-bar");
    const progressTrack = document.querySelector(".registration-progress__track");
    const stepLabel = document.querySelector("#registration-step-label");
    const nextButton = document.querySelector("#register-next");
    const backButton = document.querySelector("#register-back");
    const dniLookupMessage = document.querySelector("#dni-lookup-message");
    let currentStep = 1;
    let continueAfterAvailability = false;
    let dniLookupPending = false;
    let dniLookupSequence = 0;
    let ultimoDniConsultado = "";
    let dniLookupTimeout;

    function establecerNombresSoloLectura(bloquear) {
        registerForm.elements.nombre.readOnly = bloquear;
        registerForm.elements.apellido.readOnly = bloquear;
    }

    function fieldFeedback(input) {
        return document.getElementById(`${input.id}-feedback`);
    }

    function setFieldState(input, state, message) {
        const feedback = fieldFeedback(input);
        if (!feedback) return;
        input.classList.toggle("input-error", state === "error");
        input.classList.toggle("input-success", state === "success");
        input.setAttribute("aria-invalid", state === "error" ? "true" : "false");
        feedback.textContent = message;
        feedback.dataset.state = state;
    }

    function phoneRegion() {
        return registerForm.querySelector("#telefonoPrefijo").value;
    }

    function nombrePaisSeleccionado() {
        const option = registerForm.querySelector("#telefonoPrefijo").selectedOptions[0];
        return option.textContent.replace(/^\+\d+\s*/, "").trim();
    }

    function listarDigitos(longitudes) {
        if (longitudes.length === 1) return String(longitudes[0]);
        if (longitudes.length === 2) return `${longitudes[0]} o ${longitudes[1]}`;
        return `${longitudes.slice(0, -1).join(", ")} o ${longitudes[longitudes.length - 1]}`;
    }

    function analizarTelefono() {
        const input = registerForm.elements.telefono;
        const option = registerForm.querySelector("#telefonoPrefijo").selectedOptions[0];
        const region = option.value;
        const prefijo = option.dataset.prefijo;
        const codigo = prefijo.replace(/^\+/, "");
        const regla = reglasTelefono[region];
        const empezoConMas = input.value.trim().startsWith("+");
        let nacional = input.value.replace(/\D/g, "");

        if (empezoConMas) {
            return {
                region,
                prefijo,
                regla,
                empezoConMas,
                codigoCoincide: nacional.startsWith(codigo),
                e164: `+${nacional}`,
                nacional: nacional.startsWith(codigo) ? nacional.slice(codigo.length) : nacional
            };
        }

        if (regla && nacional.startsWith(codigo) && nacional.length > codigo.length) {
            const resto = nacional.slice(codigo.length);
            if (regla.longitudes.includes(resto.length)) {
                nacional = resto;
            }
        }
        if (regla && nacional.startsWith("0") && regla.longitudes.includes(nacional.length - 1)) {
            nacional = nacional.slice(1);
        }

        return {
            region,
            prefijo,
            regla,
            empezoConMas,
            codigoCoincide: true,
            e164: `${prefijo}${nacional}`,
            nacional
        };
    }

    function normalizedPhone() {
        return analizarTelefono().e164;
    }

    function evaluarTelefono() {
        const analisis = analizarTelefono();
        const regla = analisis.regla;
        const digitos = analisis.nacional;
        const bruto = registerForm.elements.telefono.value.replace(/\s/g, "");

        if (bruto && !/^\+?\d*$/.test(bruto)) {
            return { ...analisis, valido: false, incompleto: false,
                motivo: "El teléfono solo debe contener números; no se permiten letras ni símbolos." };
        }

        if (!digitos) {
            return { ...analisis, valido: false, incompleto: true,
                motivo: "El teléfono es obligatorio." };
        }

        if (!regla) {
            const valido = /^\+[1-9]\d{7,14}$/.test(analisis.e164);
            return { ...analisis, valido, incompleto: false,
                motivo: "Ingresa un teléfono válido para el país seleccionado." };
        }

        const nombre = nombrePaisSeleccionado();
        const textoLongitud = `debe tener ${listarDigitos(regla.longitudes)} dígitos`;

        if (analisis.empezoConMas && !analisis.codigoCoincide) {
            return { ...analisis, valido: false, incompleto: false,
                motivo: `El número no corresponde al prefijo de ${nombre}.` };
        }

        const minima = Math.min(...regla.longitudes);
        if (digitos.length < minima) {
            return { ...analisis, valido: false, incompleto: true,
                motivo: `El teléfono de ${nombre} ${textoLongitud}.` };
        }

        if (!regla.longitudes.includes(digitos.length)) {
            return { ...analisis, valido: false, incompleto: false,
                motivo: `El teléfono de ${nombre} ${textoLongitud}.` };
        }

        if (regla.iniciaCon && !digitos.startsWith(regla.iniciaCon)) {
            return { ...analisis, valido: false, incompleto: false,
                motivo: `El teléfono de ${nombre} ${textoLongitud} y debe empezar con ${regla.iniciaCon}.` };
        }

        return { ...analisis, valido: true, incompleto: false, motivo: "" };
    }

    function validatePhone(mostrarError) {
        const input = registerForm.elements.telefono;
        const resultado = evaluarTelefono();
        if (resultado.valido) {
            setFieldState(input, "", "");
            return true;
        }
        if (resultado.incompleto && mostrarError !== true) {
            setFieldState(input, "", "");
            return false;
        }
        setFieldState(input, "error", resultado.motivo);
        return false;
    }

    function aplicarMaximoTelefono() {
        const regla = reglasTelefono[phoneRegion()];
        const input = registerForm.elements.telefono;
        input.maxLength = regla ? Math.max(...regla.longitudes) + 8 : 16;
    }

    function validateEmail() {
        const input = registerForm.elements.correoElectronico;
        const value = input.value.trim().toLowerCase();
        const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
        if (!emailRegex.test(value)) {
            setFieldState(input, "error", "Ingresa un correo electrónico válido.");
            return false;
        }
        const domain = value.substring(value.lastIndexOf("@") + 1);
        if (disposableDomains.has(domain)) {
            setFieldState(input, "error", "No se aceptan correos temporales o desechables.");
            return false;
        }
        if (!domainsAllowed.has(domain)) {
            setFieldState(input, "error",
                `Usa uno de estos dominios permitidos: ${[...domainsAllowed].join(", ")}.`);
            return false;
        }
        input.value = value;
        setFieldState(input, "", "");
        return true;
    }

    function validateEmailConfirmation() {
        const input = registerForm.elements.confirmCorreoElectronico;
        if (!input.value.trim()) {
            setFieldState(input, "", "");
            return false;
        }
        const email = registerForm.elements.correoElectronico.value.trim().toLowerCase();
        const confirmation = input.value.trim().toLowerCase();
        const matches = email !== "" && confirmation === email;
        setFieldState(input, matches ? "success" : "error",
            matches ? "Los correos coinciden." : "Los correos no coinciden.");
        return matches;
    }

    function validateDocument() {
        const type = registerForm.elements.tipoDocumento.value;
        const input = registerForm.elements.numDocumento;
        const value = input.value.trim().toUpperCase();
        if (!["DNI", "CE", "PASAPORTE"].includes(type)) {
            setFieldState(input, "error", "Selecciona un tipo de documento válido.");
            return false;
        }
        const valid = type === "DNI"
            ? /^\d{8}$/.test(value)
            : /^[A-Z0-9]{6,20}$/.test(value);
        if (!valid) {
            setFieldState(input, "error", type === "DNI"
                ? "El DNI debe tener exactamente 8 dígitos."
                : "Usa entre 6 y 20 letras o números.");
            return false;
        }
        input.value = value;
        setFieldState(input, "", "");
        return true;
    }

    async function consultarDniAutomaticamente() {
        const fields = registerForm.elements;
        if (fields.tipoDocumento.value !== "DNI"
                || fields.paisEmisionDoc.value !== "PER"
                || !validateDocument()) {
            return;
        }

        const numeroDocumento = fields.numDocumento.value.trim();
        if (numeroDocumento === ultimoDniConsultado || dniLookupPending) return;

        ultimoDniConsultado = numeroDocumento;
        dniLookupPending = true;
        const secuencia = ++dniLookupSequence;
        mostrarMensaje(dniLookupMessage, "Completando datos desde API Perú…", "pending");

        try {
            const resultado = await sendJson("/api/auth/client/dni/lookup", {
                tipoDocumento: fields.tipoDocumento.value,
                paisEmisionDoc: fields.paisEmisionDoc.value,
                numeroDocumento
            });
            if (secuencia !== dniLookupSequence
                    || fields.numDocumento.value.trim() !== numeroDocumento
                    || fields.tipoDocumento.value !== "DNI"
                    || fields.paisEmisionDoc.value !== "PER") {
                return;
            }
            fields.nombre.value = resultado.nombre;
            fields.apellido.value = resultado.apellido;
            establecerNombresSoloLectura(true);
            validateName(fields.nombre, "El nombre");
            validateName(fields.apellido, "El apellido");
            if (fields.password.value) validatePassword();
            mostrarMensaje(dniLookupMessage,
                "Nombres y apellidos completados y bloqueados según la consulta del DNI.", "success");
        } catch (error) {
            if (secuencia === dniLookupSequence) {
                mostrarMensaje(dniLookupMessage,
                    error.message || "No se pudo consultar el DNI. Puedes completar tus datos manualmente.",
                    "error");
            }
        } finally {
            if (secuencia === dniLookupSequence) {
                dniLookupPending = false;
                refreshCreateButton();
            }
        }
    }

    function programarConsultaDni() {
        clearTimeout(dniLookupTimeout);
        const fields = registerForm.elements;
        if (fields.tipoDocumento.value === "DNI"
                && fields.paisEmisionDoc.value === "PER"
                && /^\d{8}$/.test(fields.numDocumento.value.trim())) {
            dniLookupTimeout = setTimeout(() => {
                void consultarDniAutomaticamente();
            }, 500);
        }
    }

    function validateAge() {
        const input = registerForm.elements.edad;
        const age = Number(input.value);
        const valid = input.value !== "" && Number.isInteger(age) && age >= 18 && age <= 120;
        setFieldState(input, valid ? "success" : "error",
            valid ? "Edad válida." : "Ingresa una edad entre 18 y 120 años.");
        return valid;
    }

    function validatePrivacyConsent() {
        const aceptaTerminos = registerForm.elements.aceptaTerminos;
        const aceptaPrivacidad = registerForm.elements.aceptaPoliticaPrivacidad;
        const terminosOk = aceptaTerminos.checked;
        const privacidadOk = aceptaPrivacidad.checked;

        setFieldState(aceptaTerminos, terminosOk ? "success" : "error",
            terminosOk ? "Aceptación de Términos registrada."
                : "Debes aceptar los Términos y Condiciones.");
        setFieldState(aceptaPrivacidad, privacidadOk ? "success" : "error",
            privacidadOk ? "Aceptación de la Política registrada."
                : "Debes aceptar la Política de Datos Personales.");
        return terminosOk && privacidadOk;
    }

    function normalizePasswordText(value) {
        return String(value || "").normalize("NFKC").toLowerCase();
    }

    function passwordHasPersonalData(password) {
        const personalValues = [
            registerForm.elements.nombre.value,
            registerForm.elements.apellido.value,
            registerForm.elements.correoElectronico.value.split("@")[0],
            registerForm.elements.numDocumento.value
        ];
        return personalValues.some((value) => {
            const normalized = normalizePasswordText(value).replace(/[^\p{L}\p{N}]/gu, "");
            return Array.from(normalized).length >= 3
                && normalizePasswordText(password).includes(normalized);
        });
    }

    function validatePassword() {
        const input = registerForm.elements.password;
        const password = input.value;
        const characters = Array.from(password).length;
        const bytes = new TextEncoder().encode(password).length;
        const normalized = normalizePasswordText(password);
        const personalData = passwordHasPersonalData(password);
        const prohibited = commonPasswords.has(normalized);
        const valid = characters >= 8 && characters <= 20 && bytes <= 72
            && !prohibited && !personalData;

        let strength = "very-weak";
        let label = "Muy débil";
        if (valid && characters >= 18) {
            strength = "very-strong";
            label = "Muy fuerte";
        } else if (valid && characters >= 15) {
            strength = "strong";
            label = "Fuerte";
        } else if (valid && characters >= 12) {
            strength = "acceptable";
            label = "Aceptable";
        } else if (valid) {
            strength = "weak";
            label = "Débil";
        }

        document.getElementById("password-strength-label").textContent = label;
        const strengthBar = document.getElementById("password-strength-bar");
        strengthBar.dataset.strength = password ? strength : "empty";
        strengthBar.style.width = password
            ? ({ "very-weak": "12%", weak: "30%", acceptable: "55%", strong: "78%", "very-strong": "100%" }[strength])
            : "0%";

        const feedback = fieldFeedback(input);
        if (!password) {
            setFieldState(input, "", "");
        } else if (prohibited) {
            setFieldState(input, "error", "Esta contraseña es común; elige una frase más larga y única para ti.");
        } else if (personalData) {
            setFieldState(input, "error", "No incluyas tu nombre, apellido, correo o documento.");
        } else if (characters < 8 || characters > 20 || bytes > 72) {
            setFieldState(input, "error", "Usa entre 8 y 20 caracteres.");
        } else {
            setFieldState(input, "success", "Longitud válida.");
        }
        return valid;
    }

    function validatePasswordConfirmation() {
        const input = registerForm.elements.confirmPassword;
        const matches = input.value.length > 0 && input.value === registerForm.elements.password.value;
        if (!input.value) {
            setFieldState(input, "", "");
            return false;
        }
        setFieldState(input, matches ? "success" : "error",
            matches ? "Las contraseñas coinciden." : "Las contraseñas no coinciden.");
        return matches;
    }

    function validateName(input, label) {
        const value = input.value.trim();
        if (!value) {
            setFieldState(input, "error", `${label} es obligatorio.`);
            return false;
        }
        if (value.length < 2 || value.length > 100) {
            setFieldState(input, "error", `${label} debe tener entre 2 y 100 caracteres.`);
            return false;
        }
        if (!/^[A-Za-zÁÉÍÓÚáéíóúÑñ\s]+$/.test(value)) {
            setFieldState(input, "error", `${label} solo admite letras y espacios; quita los números o símbolos.`);
            return false;
        }
        input.value = value;
        setFieldState(input, "", "");
        return true;
    }

    function validateAvailability(input, field, value, type, region) {
        clearTimeout(pendingChecks.get(field));
        if (!value) {
            availabilityState.set(field, "invalid");
            refreshCreateButton();
            return;
        }
        const sequence = (availabilitySequence.get(field) || 0) + 1;
        availabilitySequence.set(field, sequence);
        availabilityState.set(field, "pending");
        setFieldState(input, "pending",
            field === "telefono" ? "Verificando el teléfono..." : "");
        refreshCreateButton();
        pendingChecks.set(field, setTimeout(async () => {
            const params = new URLSearchParams({ campo: field, valor: value });
            if (type) params.set("tipoDocumento", type);
            if (region) params.set("paisTelefono", region);
            try {
                const response = await fetch(`/api/auth/client/disponibilidad?${params}`, {
                    method: "GET",
                    credentials: "same-origin",
                    cache: "no-store"
                });
                const result = await response.json();
                if (availabilitySequence.get(field) !== sequence) return;
                availabilityState.set(field, response.ok && result.disponible ? "available" : "unavailable");
                setFieldState(input, result.disponible ? "success" : "error", result.mensaje);
            } catch {
                if (availabilitySequence.get(field) !== sequence) return;
                availabilityState.set(field, "error");
                setFieldState(input, "error", "No se pudo comprobar la disponibilidad. Inténtalo de nuevo.");
            } finally {
                if (availabilitySequence.get(field) === sequence) {
                    refreshCreateButton();
                    avanzarSiDisponibilidadConfirmada();
                }
            }
        }, 500));
    }

    function avanzarSiDisponibilidadConfirmada() {
        if (!continueAfterAvailability
                || ["documento", "telefono"].some((field) => availabilityState.get(field) === "pending")) {
            return;
        }

        continueAfterAvailability = false;
        if (["documento", "telefono"].every(
            (field) => availabilityState.get(field) === "available")
                && validarPasoPersonal()) {
            borrarMensaje(registerMessage);
            cambiarPaso(2);
            return;
        }

        const cantidad = registerForm.querySelectorAll('[data-step="1"] .input-error').length;
        mostrarMensaje(registerMessage,
            cantidad
                ? `No se pudo validar la disponibilidad. Corrige ${cantidad} campo${cantidad === 1 ? "" : "s"} señalado${cantidad === 1 ? "" : "s"}.`
                : "No se pudo confirmar la disponibilidad del documento o teléfono. Vuelve a intentarlo.",
            "error");
    }

    function cambiarPaso(step) {
        currentStep = step;
        steps.forEach((panel) => {
            const active = Number(panel.dataset.step) === step;
            panel.hidden = !active;
            panel.setAttribute("aria-hidden", String(!active));
        });
        progressItems.forEach((item) => {
            if (Number(item.dataset.registrationStep) === step) {
                item.setAttribute("aria-current", "step");
            } else {
                item.removeAttribute("aria-current");
            }
        });
        progressTrack.setAttribute("aria-valuenow", String(step));
        progressBar.style.width = `${((step - 1) / (steps.length - 1)) * 100}%`;
        stepLabel.textContent = [
            "",
            "Paso 1 de 2: Datos personales",
            "Paso 2 de 2: Correo y contraseña"
        ][step];
        backButton.hidden = step === 1;
        nextButton.hidden = step !== 1;
        registerSubmit.hidden = step !== 2;
        steps[step - 1].focus({ preventScroll: true });
        const scrollBehavior = window.matchMedia("(prefers-reduced-motion: reduce)").matches
            ? "auto"
            : "smooth";
        registerForm.closest(".login-layout").scrollIntoView({
            behavior: scrollBehavior,
            block: "start"
        });
    }

    function validarPasoPersonal() {
        const nombreValido = validateName(registerForm.elements.nombre, "El nombre");
        const apellidoValido = validateName(registerForm.elements.apellido, "El apellido");
        const documentoValido = validateDocument();
        const telefonoValido = validatePhone(true);
        const edadValida = validateAge();
        const paisInput = registerForm.elements.paisEmisionDoc;
        const paisValido = /^[A-Z]{3}$/.test(paisInput.value);
        setFieldState(paisInput, paisValido ? "" : "error",
            paisValido ? "" : "Selecciona el país que emitió tu documento.");
        const privacidadValida = validatePrivacyConsent();
        return nombreValido && apellidoValido && documentoValido && telefonoValido
            && edadValida && paisValido && privacidadValida;
    }

    function validarPasoCredenciales() {
        const correoValido = validateEmail();
        const confirmacionCorreoValida = validateEmailConfirmation();
        const passwordValida = validatePassword();
        const confirmacionValida = validatePasswordConfirmation();
        return correoValido && confirmacionCorreoValida && passwordValida && confirmacionValida;
    }

    function refreshCreateButton() {
        if (!registerSubmit) return;
        const fields = registerForm.elements;
        const personalValido = /^[A-Za-zÁÉÍÓÚáéíóúÑñ\s]{2,100}$/.test(fields.nombre.value.trim())
            && /^[A-Za-zÁÉÍÓÚáéíóúÑñ\s]{2,100}$/.test(fields.apellido.value.trim())
            && (fields.tipoDocumento.value === "DNI"
                ? /^\d{8}$/.test(fields.numDocumento.value.trim())
                : /^[A-Z0-9]{6,20}$/i.test(fields.numDocumento.value.trim()))
            && evaluarTelefono().valido
            && Number.isInteger(Number(fields.edad.value))
            && Number(fields.edad.value) >= 18 && Number(fields.edad.value) <= 120
            && fields.aceptaTerminos.checked
            && fields.aceptaPoliticaPrivacidad.checked
            && availabilityState.get("documento") === "available"
            && availabilityState.get("telefono") === "available";
        const email = fields.correoElectronico.value.trim().toLowerCase();
        const emailConfirmation = fields.confirmCorreoElectronico.value.trim().toLowerCase();
        const emailDomain = email.substring(email.lastIndexOf("@") + 1);
        const password = fields.password.value;
        const passwordLength = Array.from(password).length;
        const passwordValid = passwordLength >= 8 && passwordLength <= 20
            && new TextEncoder().encode(password).length <= 72
            && !commonPasswords.has(normalizePasswordText(password))
            && !passwordHasPersonalData(password);
        const credentialsValid = /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)
            && domainsAllowed.has(emailDomain) && !disposableDomains.has(emailDomain)
            && availabilityState.get("correo") === "available"
            && emailConfirmation === email
            && passwordValid && password === fields.confirmPassword.value;
        registerSubmit.disabled = !(personalValido && credentialsValid);
    }

    function actualizarEstadoDisponible(field) {
        continueAfterAvailability = false;
        availabilitySequence.set(field, (availabilitySequence.get(field) || 0) + 1);
        availabilityState.delete(field);
        refreshCreateButton();
    }

    registerForm.elements.correoElectronico.addEventListener("input", () => {
        clearTimeout(pendingChecks.get("correo"));
        actualizarEstadoDisponible("correo");
        validateEmail();
        if (registerForm.elements.confirmCorreoElectronico.value) validateEmailConfirmation();
        if (registerForm.elements.password.value) validatePassword();
        refreshCreateButton();
    });
    registerForm.elements.correoElectronico.addEventListener("blur", () => {
        if (validateEmail()) {
            validateAvailability(registerForm.elements.correoElectronico, "correo",
                registerForm.elements.correoElectronico.value.trim().toLowerCase());
        }
    });
    registerForm.elements.confirmCorreoElectronico.addEventListener("input", () => {
        validateEmailConfirmation();
        refreshCreateButton();
    });
    registerForm.elements.confirmCorreoElectronico.addEventListener("blur", validateEmailConfirmation);
    registerForm.elements.numDocumento.addEventListener("input", () => {
        clearTimeout(pendingChecks.get("documento"));
        actualizarEstadoDisponible("documento");
        establecerNombresSoloLectura(false);
        ultimoDniConsultado = "";
        dniLookupSequence++;
        dniLookupPending = false;
        borrarMensaje(dniLookupMessage);
        const documentoValido = validateDocument();
        if (documentoValido) programarConsultaDni();
        if (registerForm.elements.password.value) validatePassword();
    });
    registerForm.elements.numDocumento.addEventListener("blur", () => {
        clearTimeout(dniLookupTimeout);
        if (validateDocument()) {
            validateAvailability(registerForm.elements.numDocumento, "documento",
                registerForm.elements.numDocumento.value.trim().toUpperCase(),
                registerForm.elements.tipoDocumento.value);
        }
        void consultarDniAutomaticamente();
    });
    registerForm.elements.tipoDocumento.addEventListener("change", () => {
        clearTimeout(pendingChecks.get("documento"));
        actualizarEstadoDisponible("documento");
        establecerNombresSoloLectura(false);
        ultimoDniConsultado = "";
        dniLookupSequence++;
        dniLookupPending = false;
        clearTimeout(dniLookupTimeout);
        if (validateDocument()) programarConsultaDni();
    });
    registerForm.elements.paisEmisionDoc.addEventListener("change", () => {
        establecerNombresSoloLectura(false);
        ultimoDniConsultado = "";
        dniLookupSequence++;
        dniLookupPending = false;
        clearTimeout(dniLookupTimeout);
        programarConsultaDni();
    });

    registerForm.elements.telefono.addEventListener("input", () => {
        clearTimeout(pendingChecks.get("telefono"));
        actualizarEstadoDisponible("telefono");
        if (validatePhone()) {
            validateAvailability(registerForm.elements.telefono, "telefono", normalizedPhone(),
                null, phoneRegion());
        }
    });
    registerForm.elements.telefono.addEventListener("blur", () => {
        if (validatePhone(true) && availabilityState.get("telefono") !== "available"
                && availabilityState.get("telefono") !== "pending") {
            validateAvailability(registerForm.elements.telefono, "telefono", normalizedPhone(),
                null, phoneRegion());
        }
    });
    registerForm.querySelector("#telefonoPrefijo").addEventListener("change", () => {
        aplicarMaximoTelefono();
        clearTimeout(pendingChecks.get("telefono"));
        actualizarEstadoDisponible("telefono");
        if (validatePhone(true)) {
            validateAvailability(registerForm.elements.telefono, "telefono", normalizedPhone(),
                null, phoneRegion());
        }
    });
    registerForm.elements.nombre.addEventListener("input", () => {
        validateName(registerForm.elements.nombre, "El nombre");
        if (registerForm.elements.password.value) validatePassword();
    });
    registerForm.elements.apellido.addEventListener("input", () => validateName(registerForm.elements.apellido, "El apellido"));
    registerForm.elements.edad.addEventListener("input", validateAge);
    registerForm.elements.aceptaTerminos.addEventListener("change", validatePrivacyConsent);
    registerForm.elements.aceptaPoliticaPrivacidad.addEventListener("change", validatePrivacyConsent);
    registerForm.elements.password.addEventListener("input", () => {
        validatePassword();
        validatePasswordConfirmation();
        refreshCreateButton();
    });
    registerForm.elements.confirmPassword.addEventListener("input", () => {
        validatePasswordConfirmation();
        refreshCreateButton();
    });
    function alEditarRegistro() {
        if (registerMessage.dataset.state === "error") borrarMensaje(registerMessage);
        refreshCreateButton();
    }
    registerForm.addEventListener("input", alEditarRegistro);
    registerForm.addEventListener("change", alEditarRegistro);
    registerForm.querySelectorAll("[data-toggle-password]").forEach((button) => {
        button.addEventListener("click", () => {
            const input = registerForm.elements[button.dataset.togglePassword];
            const mostrar = input.type === "password";
            input.type = mostrar ? "text" : "password";
            button.classList.toggle("is-visible", mostrar);
            button.setAttribute("aria-pressed", String(mostrar));
            button.setAttribute("aria-label", `${mostrar ? "Ocultar" : "Mostrar"} contraseña`);
        });
    });

    nextButton.addEventListener("click", () => {
        limpiarErrores(registerForm);
        if (!validarPasoPersonal()) {
            const cantidad = registerForm.querySelectorAll('[data-step="1"] .input-error').length;
            mostrarMensaje(registerMessage,
                `No puedes continuar todavía. Corrige ${cantidad} campo${cantidad === 1 ? "" : "s"} señalado${cantidad === 1 ? "" : "s"} en datos personales.`,
                "error");
            registerForm.querySelector('[data-step="1"] .input-error')?.focus();
            return;
        }
        const datosDisponibles = ["documento", "telefono"].every(
            (field) => availabilityState.get(field) === "available");
        if (!datosDisponibles) {
            continueAfterAvailability = true;
            if (availabilityState.get("documento") !== "available") {
                validateAvailability(registerForm.elements.numDocumento, "documento",
                    registerForm.elements.numDocumento.value.trim().toUpperCase(),
                    registerForm.elements.tipoDocumento.value);
            }
            if (availabilityState.get("telefono") !== "available") {
                validateAvailability(registerForm.elements.telefono, "telefono", normalizedPhone(),
                    null, phoneRegion());
            }
            mostrarMensaje(registerMessage,
                "Comprobando si el documento y el teléfono están disponibles…",
                "pending");
            return;
        }
        borrarMensaje(registerMessage);
        cambiarPaso(2);
    });

    backButton.addEventListener("click", () => {
        borrarMensaje(registerMessage);
        cambiarPaso(1);
    });

    registerForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        if (currentStep !== 2) return;
        limpiarErrores(registerForm);
        borrarMensaje(registerMessage);
        if (!validarPasoPersonal() || !validarPasoCredenciales()) {
            const stepUnoTieneError = registerForm.querySelector('[data-step="1"] .input-error');
            const stepDosTieneError = registerForm.querySelector('[data-step="2"] .input-error');
            const primerPaso = stepUnoTieneError ? 1 : 2;
            const cantidad = registerForm.querySelectorAll(".input-error").length;
            mostrarMensaje(registerMessage,
                `No se pudo crear la cuenta. Corrige ${cantidad} campo${cantidad === 1 ? "" : "s"} indicado${cantidad === 1 ? "" : "s"} en los pasos del registro.`,
                "error");
            cambiarPaso(primerPaso);
            (primerPaso === 1 ? stepUnoTieneError : stepDosTieneError)?.focus();
            return;
        }
        if (registerSubmit.disabled) return;

        const formData = new FormData(registerForm);
        const correo = String(formData.get("correoElectronico") || "").trim().toLowerCase();
        mostrarMensaje(registerMessage, "Creando tu cuenta…", "pending");
        registerSubmit.disabled = true;
        registerSubmit.setAttribute("aria-busy", "true");
        backButton.disabled = true;
        formData.set("telefono", normalizedPhone());
        formData.set("paisTelefono", phoneRegion());
        formData.delete("confirmPassword");
        formData.delete("confirmCorreoElectronico");
        formData.delete("aceptaTerminos");
        formData.set("nombre", String(formData.get("nombre")).trim());
        formData.set("apellido", String(formData.get("apellido")).trim());
        formData.set("numDocumento", String(formData.get("numDocumento")).trim().toUpperCase());
        formData.set("correoElectronico", correo);

        try {
            const payload = Object.fromEntries(formData);
            payload.aceptaPoliticaPrivacidad = true;
            const result = await sendJson("/api/auth/client/register", payload);
            mostrarMensaje(registerMessage, "Cuenta creada. Iniciando sesión…", "success");
            registerForm.reset();
            redirigirTrasLogin(result.rol);
        } catch (error) {
            if (error.detalles) {
                const cantidad = mostrarErroresPorCampo(registerForm, error.detalles);
                const camposPasoUno = new Set([
                    "nombre", "apellido", "tipoDocumento", "numDocumento",
                    "paisEmisionDoc", "edad", "telefono", "paisTelefono",
                    "aceptaPoliticaPrivacidad"
                ]);
                const pasoConError = Object.keys(error.detalles)
                    .some((campo) => camposPasoUno.has(campo)) ? 1 : 2;
                mostrarMensaje(registerMessage,
                    cantidad
                        ? `El servidor encontró ${cantidad} dato${cantidad === 1 ? "" : "s"} que debes corregir.`
                        : "El servidor rechazó algunos datos. Revisa la información e inténtalo nuevamente.",
                    "error");
                cambiarPaso(pasoConError);
                registerForm.querySelector(`[data-step="${pasoConError}"] .input-error`)?.focus();
            } else {
                const mensaje = error.status >= 500
                    ? "El servicio de registro no está disponible en este momento. Inténtalo más tarde."
                    : error.status
                        ? error.message || "No fue posible crear la cuenta. Revisa los datos e inténtalo nuevamente."
                        : "No se pudo conectar con el servicio de registro. Revisa tu conexión e inténtalo nuevamente.";
                mostrarMensaje(registerMessage, mensaje, "error");
            }
        } finally {
            backButton.disabled = false;
            registerSubmit.setAttribute("aria-busy", "false");
            refreshCreateButton();
        }
    });

    const termsModal = document.querySelector("#terms-modal");
    const openTermsButton = document.querySelector("#open-terms");
    let termsTrigger = null;

    function elementosEnfocablesDelModal() {
        if (!termsModal) return [];
        return [...termsModal.querySelectorAll(
            "button, [href], input, select, textarea, [tabindex]:not([tabindex='-1'])"
        )].filter((elemento) => !elemento.disabled && elemento.offsetParent !== null);
    }

    function abrirModalTerminos() {
        if (!termsModal) return;
        termsTrigger = document.activeElement;
        termsModal.hidden = false;
        document.body.classList.add("modal-open");
        termsModal.querySelector(".terms-modal__body")?.scrollTo({ top: 0 });
        termsModal.querySelector(".terms-modal__close")?.focus();
    }

    function cerrarModalTerminos() {
        if (!termsModal || termsModal.hidden) return;
        termsModal.hidden = true;
        document.body.classList.remove("modal-open");
        if (termsTrigger && typeof termsTrigger.focus === "function") {
            termsTrigger.focus();
        }
        termsTrigger = null;
    }

    openTermsButton?.addEventListener("click", abrirModalTerminos);
    termsModal?.querySelectorAll("[data-close-terms]").forEach((elemento) => {
        elemento.addEventListener("click", cerrarModalTerminos);
    });
    document.addEventListener("keydown", (event) => {
        if (!termsModal || termsModal.hidden) return;
        if (event.key === "Escape") {
            event.preventDefault();
            cerrarModalTerminos();
            return;
        }
        if (event.key === "Tab") {
            const foco = elementosEnfocablesDelModal();
            if (!foco.length) return;
            const primero = foco[0];
            const ultimo = foco[foco.length - 1];
            if (event.shiftKey && document.activeElement === primero) {
                event.preventDefault();
                ultimo.focus();
            } else if (!event.shiftKey && document.activeElement === ultimo) {
                event.preventDefault();
                primero.focus();
            } else if (!termsModal.contains(document.activeElement)) {
                event.preventDefault();
                primero.focus();
            }
        }
    });

    aplicarMaximoTelefono();
    refreshCreateButton();
}
