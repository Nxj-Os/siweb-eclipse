(() => {
    'use strict';

    const form = document.getElementById('extension-form');
    const campoHoras = document.getElementById('horasPersonalizadas');
    const contenedorHoras = document.getElementById('custom-hours-field');
    const estado = document.getElementById('extension-availability');
    if (!form || !campoHoras || !contenedorHoras || !estado) return;

    const opciones = [...form.querySelectorAll('input[name="modalidadId"]')];
    let consultaActual = 0;
    let temporizadorCambio;

    function seleccion() {
        return opciones.find(opcion => opcion.checked);
    }

    function mostrarEstado(mensaje, clase) {
        estado.classList.remove('reserva-alert--info', 'reserva-alert--success',
            'reserva-alert--error');
        estado.classList.add(clase);
        estado.textContent = mensaje;
    }

    function fechaLegible(fecha) {
        const fechaJS = Array.isArray(fecha)
            ? new Date(fecha[0], (fecha[1] || 1) - 1, fecha[2] || 1,
                fecha[3] || 0, fecha[4] || 0, fecha[5] || 0,
                Math.floor((fecha[6] || 0) / 1000000))
            : new Date(fecha);
        if (Number.isNaN(fechaJS.getTime())) {
            throw new Error('El servidor devolvió una fecha que no se pudo interpretar.');
        }
        return new Intl.DateTimeFormat('es-PE', {
            dateStyle: 'short',
            timeStyle: 'short'
        }).format(fechaJS);
    }

    async function consultarDisponibilidad() {
        const opcion = seleccion();
        const personalizada = opcion && opcion.value === 'personalizada';
        contenedorHoras.hidden = !personalizada;
        campoHoras.disabled = !personalizada;
        campoHoras.required = Boolean(personalizada);

        if (!opcion) {
            mostrarEstado('Selecciona una duración para consultar el horario y el precio.',
                'reserva-alert--info');
            return;
        }
        if (personalizada && (!campoHoras.value || Number(campoHoras.value) < 1
            || Number(campoHoras.value) > 72)) {
            mostrarEstado('Elige entre 1 y 72 horas para consultar disponibilidad.',
                'reserva-alert--info');
            return;
        }
        const consultaId = ++consultaActual;
        const parametros = new URLSearchParams({ modalidadId: opcion.value });
        if (personalizada) parametros.set('horasPersonalizadas', campoHoras.value);
        mostrarEstado('Consultando disponibilidad actual…', 'reserva-alert--info');
        try {
            const respuesta = await fetch(
                `${form.dataset.disponibilidadUrl}?${parametros.toString()}`,
                { credentials: 'same-origin', cache: 'no-store', headers: { Accept: 'application/json' } }
            );
            let datos;
            try {
                datos = await respuesta.json();
            } catch (error) {
                if (!respuesta.ok) throw new Error(`El servidor respondió con error HTTP ${respuesta.status}.`);
                throw new Error('El servidor no devolvió una respuesta JSON válida.');
            }
            if (!respuesta.ok) {
                throw new Error(datos.detail || datos.message || datos.mensaje
                    || `El servidor respondió con error HTTP ${respuesta.status}.`);
            }
            if (consultaId !== consultaActual) return;
            const rango = `${fechaLegible(datos.fechaInicio)} – ${fechaLegible(datos.fechaFin)}`;
            const precio = new Intl.NumberFormat('es-PE', {
                style: 'currency',
                currency: 'PEN'
            }).format(Number(datos.precioEstimado));
            const mensaje = datos.disponible
                ? `Disponible: ${rango}. Precio estimado: ${precio}.`
                : `No disponible: ${rango}. Prueba una duración menor.`;
            mostrarEstado(mensaje, datos.disponible
                ? 'reserva-alert--success' : 'reserva-alert--error');
        } catch (error) {
            if (consultaId !== consultaActual) return;
            console.error('Disponibilidad de extensión:', error);
            mostrarEstado(`No se pudo actualizar la disponibilidad. ${error.message || 'Inténtalo nuevamente.'}`,
                'reserva-alert--error');
        }
    }

    function programarConsulta() {
        window.clearTimeout(temporizadorCambio);
        temporizadorCambio = window.setTimeout(consultarDisponibilidad, 250);
    }

    form.addEventListener('change', programarConsulta);
    campoHoras.addEventListener('input', programarConsulta);
    window.setInterval(() => {
        if (!document.hidden) consultarDisponibilidad();
    }, 30000);
})();
