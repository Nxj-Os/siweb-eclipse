document.addEventListener("DOMContentLoaded", async () => {
    const grid = document.getElementById("rooms");
    if (!grid) return;
    const texto = (valor) => String(valor ?? "");
    const IMAGEN_POR_DEFECTO = "/img/suite-placeholder.svg";

    const esAveria = (estado) => texto(estado).toUpperCase().includes("AVERIA");
    const claveEstado = (estado) => {
        const e = texto(estado).toUpperCase();
        if (e.includes("AVERIA")) return "averia";
        if (e.includes("LIMPI")) return "limpieza";
        if (e.includes("OCUP")) return "ocupada";
        return "disponible";
    };
    const etiquetaEstado = (estado) => {
        const e = texto(estado).toUpperCase();
        if (e.includes("AVERIA")) return "Sin servicio";
        if (e.includes("LIMPI")) return "En limpieza";
        if (e.includes("OCUP")) return "Ocupada";
        return "Disponible";
    };
    const contar = (habitaciones, predicado) => habitaciones.filter(h => predicado(texto(h.estado).toUpperCase())).length;
    const caja = document.getElementById("room-detail-dialog");
    const imagenDetalle = document.getElementById("room-detail-image");
    const resumenDetalle = document.getElementById("room-detail-summary");
    const tituloDetalle = document.getElementById("room-detail-title");
    const tarjetasPorHabitacion = new Map();
    document.getElementById("close-room-dialog")?.addEventListener("click", () => caja?.close());

    try {
        const respuesta = await fetch("/empleado/api/habitaciones", { credentials: "same-origin", cache: "no-store" });
        if (!respuesta.ok) throw new Error("HTTP " + respuesta.status);
        const habitaciones = await respuesta.json();
        document.getElementById("metric-disponibles").textContent = contar(habitaciones, e => e.includes("DISPON") || e.includes("LIBRE"));
        document.getElementById("metric-ocupadas").textContent = contar(habitaciones, e => e.includes("OCUP"));
        document.getElementById("metric-limpieza").textContent = contar(habitaciones, e => e.includes("LIMPI"));
        grid.replaceChildren();
        if (!habitaciones.length) { grid.textContent = "No hay habitaciones registradas."; return; }
        for (const h of habitaciones) {
            const clave = claveEstado(h.estado);
            const tarjeta = document.createElement("button");
            tarjeta.type = "button";
            tarjeta.className = "rack-card" + (esAveria(h.estado) ? " rack-out" : "");
            tarjeta.dataset.roomId = texto(h.id);
            tarjeta.dataset.search = [h.numero, h.tipo, h.estado].map(texto).join(" ").toLowerCase();
            tarjeta.setAttribute("aria-label", `Habitación ${texto(h.numero)}, ${etiquetaEstado(h.estado)}, ver detalles`);

            const imagen = document.createElement("img");
            imagen.src = texto(h.imagen) || IMAGEN_POR_DEFECTO;
            imagen.alt = "";
            imagen.loading = "lazy";

            const pie = document.createElement("span");
            pie.className = "rack-caption";
            const numero = document.createElement("strong");
            numero.textContent = `Habitación ${texto(h.numero)}`;
            const estado = document.createElement("span");
            estado.className = `rack-state state-${clave}`;
            estado.textContent = etiquetaEstado(h.estado);
            pie.append(numero, estado);

            tarjeta.append(imagen, pie);
            tarjetasPorHabitacion.set(texto(h.id), { habitacion: h, tarjeta, estado });
            tarjeta.addEventListener("click", () => {
                if (!caja || !imagenDetalle || !resumenDetalle || !tituloDetalle) return;
                tituloDetalle.textContent = `Habitación ${texto(h.numero)}`;
                imagenDetalle.src = texto(h.imagen) || IMAGEN_POR_DEFECTO;
                resumenDetalle.textContent =
                    `${texto(h.tipo)} · Piso ${texto(h.piso)} · Estado del rack: ${texto(h.estado)}`;
                if (!caja.open) caja.showModal();
                document.dispatchEvent(new CustomEvent("habitacion:seleccionada", { detail: h }));
            });
            grid.append(tarjeta);
        }
        document.addEventListener("habitacion:checkin", evento => {
            const tarjetaHabitacion = tarjetasPorHabitacion.get(texto(evento.detail?.id));
            if (!tarjetaHabitacion) return;
            tarjetaHabitacion.habitacion.estado = "OCUPADA";
            tarjetaHabitacion.tarjeta.dataset.search =
                [tarjetaHabitacion.habitacion.numero, tarjetaHabitacion.habitacion.tipo, "OCUPADA"]
                    .map(texto).join(" ").toLowerCase();
            tarjetaHabitacion.estado.className = "rack-state state-ocupada";
            tarjetaHabitacion.estado.textContent = "Ocupada";
            document.getElementById("metric-disponibles").textContent =
                contar(habitaciones, e => e.includes("DISPON") || e.includes("LIBRE"));
            document.getElementById("metric-ocupadas").textContent =
                contar(habitaciones, e => e.includes("OCUP"));
        });
        const filtro = document.querySelector('[data-filter="rooms"]');
        if (filtro) {
            const aplicar = () => {
                const consulta = filtro.value.toLowerCase().trim();
                grid.querySelectorAll("[data-search]").forEach(el => {
                    el.hidden = !el.dataset.search.includes(consulta);
                });
            };
            filtro.addEventListener("input", aplicar);
            aplicar();
        }
        const parametros = new URLSearchParams(window.location.search);
        const suiteFoco = parametros.get("suite");
        if (suiteFoco) {
            const objetivo = [...tarjetasPorHabitacion.values()].find(({ habitacion }) =>
                texto(habitacion.numero) === suiteFoco);
            objetivo?.tarjeta.click();
        }
    } catch (error) {
        grid.textContent = "No se pudieron cargar las habitaciones. Verifica la conexión y los permisos.";
        console.error("Rack:", error);
    }
});
