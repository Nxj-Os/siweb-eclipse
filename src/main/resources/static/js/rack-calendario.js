(() => {
    'use strict';

    const MESES = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
        'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre'];
    const DIAS = ['dom', 'lun', 'mar', 'mié', 'jue', 'vie', 'sáb'];
    const dialogo = document.getElementById('room-detail-dialog');
    const etiquetaMes = document.getElementById('room-month-label');
    const grilla = document.getElementById('room-occupancy-grid');
    const aviso = document.getElementById('room-occupancy-status');
    const listaReservas = document.getElementById('room-reservations-list');
    const botonAnterior = document.getElementById('room-month-prev');
    const botonSiguiente = document.getElementById('room-month-next');
    const reservaFoco = new URLSearchParams(window.location.search).get('reserva');

    if (!dialogo || !etiquetaMes || !grilla || !aviso) return;

    let habitacion = null;
    let ahora = new Date();
    let anio = ahora.getFullYear();
    let mes = ahora.getMonth() + 1;
    let solicitud = null;
    let intervaloActualizacion = null;

    function fechaLocal(valor) {
        const [fecha, hora = '00:00:00'] = valor.split('T');
        const [a, m, d] = fecha.split('-').map(Number);
        const [h = 0, min = 0, seg = 0] = hora.split(':').map(Number);
        return new Date(a, m - 1, d, h, min, seg);
    }

    function horaLegible(fecha) {
        return fecha.toLocaleTimeString('es-PE', {
            hour: '2-digit',
            minute: '2-digit',
            hour12: false
        });
    }

    function etiquetaReserva(reserva) {
        const inicio = fechaLocal(reserva.inicio);
        const fin = fechaLocal(reserva.fin);
        const estado = reserva.estado === 'CHECKED_IN' ? 'En curso' : 'Reservada';
        return `${estado} · ${horaLegible(inicio)}–${horaLegible(fin)} · reserva #${reserva.id}`;
    }

    function crearCelda(clase, texto) {
        const celda = document.createElement('div');
        celda.className = clase;
        if (texto) celda.textContent = texto;
        return celda;
    }

    function renderizar(datos) {
        const reservas = Array.isArray(datos.reservas) ? datos.reservas : [];
        renderizarReservas(reservas);
        grilla.replaceChildren();
        grilla.style.gridTemplateColumns = 'minmax(78px, 96px) repeat(24, minmax(24px, 1fr))';
        grilla.appendChild(crearCelda('schedule-date schedule-header', 'Día'));

        for (let hora = 0; hora < 24; hora++) {
            const encabezado = crearCelda('schedule-hour-label schedule-header',
                String(hora).padStart(2, '0'));
            encabezado.title = `${String(hora).padStart(2, '0')}:00–${String(hora + 1).padStart(2, '0')}:00`;
            grilla.appendChild(encabezado);
        }

        function renderizarReservas(reservas) {
            if (!listaReservas) return;
            listaReservas.replaceChildren();
            if (!reservas.length) {
                listaReservas.textContent = 'No hay reservas para esta habitación durante el mes.';
                return;
            }

            for (const reserva of reservas) {
                const fila = document.createElement('article');
                fila.dataset.reservaId = String(reserva.id);
                fila.className = 'room-reservation'
                    + (reserva.estado === 'CHECKED_IN' ? ' room-reservation--active' : '');
                if (reservaFoco && String(reserva.id) === reservaFoco) {
                    fila.classList.add('room-reservation--focus');
                }
                const datos = document.createElement('div');
                const huesped = document.createElement('strong');
                huesped.textContent = reserva.huesped || 'Sin huésped';
                const fechas = document.createElement('p');
                fechas.textContent = `${fechaLocal(reserva.inicio).toLocaleString('es-PE')} – `
                    + fechaLocal(reserva.fin).toLocaleString('es-PE');
                const estado = document.createElement('p');
                estado.textContent = reserva.estado === 'CHECKED_IN' ? 'Check-in realizado' : 'Confirmada';
                datos.append(huesped, fechas, estado);
                fila.appendChild(datos);

                if (reserva.estado === 'CONFIRMADA') {
                    const boton = document.createElement('button');
                    boton.type = 'button';
                    boton.textContent = 'Registrar check-in';
                    boton.addEventListener('click', () => registrarCheckIn(reserva.id, boton));
                    fila.appendChild(boton);
                }
                listaReservas.appendChild(fila);
            }
            if (reservaFoco) {
                const foco = [...listaReservas.children].find(fila =>
                    fila.dataset.reservaId === reservaFoco);
                foco?.scrollIntoView({ block: 'center', behavior: 'smooth' });
            }
        }

        async function registrarCheckIn(reservaId, boton) {
            if (!habitacion || !boton) return;
            boton.disabled = true;
            aviso.textContent = 'Registrando el check-in...';
            try {
                const cabeceraCsrf = document.querySelector('meta[name="_csrf_header"]')?.content;
                const tokenCsrf = document.querySelector('meta[name="_csrf"]')?.content;
                const respuesta = await fetch(
                    `/empleado/api/habitaciones/${encodeURIComponent(habitacion.id)}/reservas/`
                    + `${encodeURIComponent(reservaId)}/check-in`,
                    {
                        method: 'POST',
                        credentials: 'same-origin',
                        headers: {
                            Accept: 'application/json',
                            [cabeceraCsrf || 'X-CSRF-TOKEN']: tokenCsrf || ''
                        }
                    });
                const datos = await respuesta.json().catch(() => ({}));
                if (!respuesta.ok) {
                    throw new Error(datos.mensaje || 'No se pudo registrar el check-in.');
                }
                aviso.textContent = `Check-in registrado para la habitación ${habitacion.numero}.`;
                document.dispatchEvent(new CustomEvent('habitacion:checkin', {
                    detail: { id: habitacion.id, reservaId }
                }));
                await cargarOcupacion(true);
                aviso.textContent =
                    `Check-in registrado para la habitación ${habitacion.numero}.`;
            } catch (error) {
                aviso.textContent = error.message || 'No se pudo completar el check-in.';
                console.error('Check-in desde rack:', error);
                boton.disabled = false;
            }
        }

        for (let dia = 1; dia <= datos.dias; dia++) {
            const inicioDia = new Date(datos.anio, datos.mes - 1, dia);
            const finDia = new Date(datos.anio, datos.mes - 1, dia + 1);
            const etiquetaDia = `${DIAS[inicioDia.getDay()]} ${dia}`;
            const reservasDia = reservas.filter(reserva =>
                fechaLocal(reserva.inicio) < finDia && fechaLocal(reserva.fin) > inicioDia);
            const esHoy = datos.hoy === [
                datos.anio,
                String(datos.mes).padStart(2, '0'),
                String(dia).padStart(2, '0')
            ].join('-');
            const celdaDia = crearCelda(
                `schedule-date${esHoy ? ' schedule-date--today' : ''}`,
                etiquetaDia);
            celdaDia.title = inicioDia.toLocaleDateString('es-PE', {
                weekday: 'long',
                day: 'numeric',
                month: 'long',
                year: 'numeric'
            });
            grilla.appendChild(celdaDia);

            for (let hora = 0; hora < 24; hora++) {
                const inicioHora = new Date(datos.anio, datos.mes - 1, dia, hora);
                const finHora = new Date(datos.anio, datos.mes - 1, dia, hora + 1);
                const reservasHora = reservasDia.filter(reserva =>
                    fechaLocal(reserva.inicio) < finHora && fechaLocal(reserva.fin) > inicioHora);
                const enCurso = reservasHora.some(reserva => reserva.estado === 'CHECKED_IN');
                const claseEstado = !reservasHora.length ? 'free' : enCurso ? 'occupied' : 'reserved';
                const celdaHora = crearCelda(`schedule-hour schedule-hour--${claseEstado}`);
                const detalles = reservasHora.map(etiquetaReserva);
                celdaHora.title = detalles.length ? detalles.join('\n') : 'Disponible';
                celdaHora.setAttribute('aria-label',
                    `${etiquetaDia}, ${String(hora).padStart(2, '0')}:00: ` +
                    (detalles.length ? detalles.join('; ') : 'Disponible'));
                grilla.appendChild(celdaHora);
            }
        }
    }

    async function cargarOcupacion(cancelarAnterior) {
        if (!habitacion) return;
        if (solicitud) {
            if (!cancelarAnterior) return;
            solicitud.abort();
        }

        const actual = new AbortController();
        solicitud = actual;
        etiquetaMes.textContent = `${MESES[mes - 1]} ${anio}`;
        aviso.textContent = 'Cargando disponibilidad...';

        try {
            const respuesta = await fetch(
                `/empleado/api/habitaciones/${encodeURIComponent(habitacion.id)}/ocupacion?anio=${anio}&mes=${mes}`,
                { credentials: 'same-origin', cache: 'no-store', signal: actual.signal });
            if (!respuesta.ok) throw new Error(`HTTP ${respuesta.status}`);
            const datos = await respuesta.json();
            if (solicitud !== actual) return;
            renderizar(datos);
            aviso.textContent = `Actualizado ${new Date().toLocaleTimeString('es-PE', {
                hour: '2-digit',
                minute: '2-digit',
                second: '2-digit',
                hour12: false
            })}. Se actualiza automáticamente.`;
        } catch (error) {
            if (error.name === 'AbortError' || solicitud !== actual) return;
            grilla.replaceChildren();
            aviso.textContent = 'No se pudo cargar la ocupación. Verifica la conexión y los permisos.';
            console.error('Ocupación de habitación:', error);
        } finally {
            if (solicitud === actual) solicitud = null;
        }
    }

    function moverMes(paso) {
        const fecha = new Date(anio, mes - 1 + paso, 1);
        anio = fecha.getFullYear();
        mes = fecha.getMonth() + 1;
        cargarOcupacion(true);
    }

    function iniciarActualizacion() {
        window.clearInterval(intervaloActualizacion);
        intervaloActualizacion = window.setInterval(() => {
            if (dialogo.open) cargarOcupacion(false);
        }, 30000);
    }

    document.addEventListener('habitacion:seleccionada', evento => {
        habitacion = evento.detail;
        ahora = new Date();
        anio = ahora.getFullYear();
        mes = ahora.getMonth() + 1;
        cargarOcupacion(true);
        iniciarActualizacion();
    });

    dialogo.addEventListener('close', () => {
        window.clearInterval(intervaloActualizacion);
        intervaloActualizacion = null;
        if (solicitud) {
            solicitud.abort();
            solicitud = null;
        }
    });

    botonAnterior?.addEventListener('click', () => moverMes(-1));
    botonSiguiente?.addEventListener('click', () => moverMes(1));
})();
