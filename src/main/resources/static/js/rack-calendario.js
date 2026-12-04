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
            const mayor = hora % 6 === 0;
            const encabezado = crearCelda(
                'schedule-hour-label schedule-header'
                + (mayor ? ' schedule-hour-label--major' : ''),
                String(hora).padStart(2, '0'));
            encabezado.title = `${String(hora).padStart(2, '0')}:00–${String(hora + 1).padStart(2, '0')}:00`;
            grilla.appendChild(encabezado);
        }

        function renderizarReservas(reservas) {
            if (!listaReservas) return;
            listaReservas.replaceChildren();
            if (!reservas.length) {
                const vacio = document.createElement('p');
                vacio.className = 'room-reservations-empty';
                vacio.textContent = 'No hay reservas para esta habitación durante el mes.';
                listaReservas.appendChild(vacio);
                return;
            }

            for (const reserva of reservas) {
                const activa = reserva.estado === 'CHECKED_IN';
                const fila = document.createElement('article');
                fila.dataset.reservaId = String(reserva.id);
                fila.className = 'room-reservation'
                    + (activa ? ' room-reservation--active' : '');
                if (reservaFoco && String(reserva.id) === reservaFoco) {
                    fila.classList.add('room-reservation--focus');
                }

                const datos = document.createElement('div');
                datos.className = 'room-reservation__data';
                const codigo = document.createElement('p');
                codigo.className = 'room-reservation__code';
                codigo.textContent = `Reserva #${reserva.id}`;
                const huesped = document.createElement('strong');
                huesped.textContent = reserva.huesped || 'Sin huésped';
                const fechas = document.createElement('p');
                fechas.textContent = `${fechaLocal(reserva.inicio).toLocaleString('es-PE')} – `
                    + fechaLocal(reserva.fin).toLocaleString('es-PE');
                datos.append(codigo, huesped, fechas);

                const acciones = document.createElement('div');
                acciones.className = 'room-reservation__actions';
                const insignia = document.createElement('span');
                insignia.className = 'room-reservation__badge'
                    + (activa ? ' room-reservation__badge--active'
                        : ' room-reservation__badge--pending');
                insignia.textContent = activa ? 'En curso' : 'Reservada';
                acciones.appendChild(insignia);

                if (reserva.estado === 'CONFIRMADA') {
                    const enlace = document.createElement('a');
                    enlace.className = 'room-reservation__cta';
                    enlace.href = `/recepcion/reservas?reserva=${encodeURIComponent(reserva.id)}`;
                    enlace.textContent = 'Validar reservas';
                    acciones.appendChild(enlace);
                }

                fila.append(datos, acciones);
                listaReservas.appendChild(fila);
            }
            if (reservaFoco) {
                const foco = [...listaReservas.children].find(fila =>
                    fila.dataset.reservaId === reservaFoco);
                foco?.scrollIntoView({ block: 'center', behavior: 'smooth' });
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
            const finde = inicioDia.getDay() === 0 || inicioDia.getDay() === 6;
            const alterna = dia % 2 === 0;
            const celdaDia = document.createElement('div');
            celdaDia.className = 'schedule-date'
                + (esHoy ? ' schedule-date--today' : '')
                + (finde && !esHoy ? ' schedule-date--weekend' : '')
                + (alterna ? ' schedule-row--alt' : '');
            const diaSemana = document.createElement('small');
            diaSemana.textContent = DIAS[inicioDia.getDay()];
            const numeroDia = document.createElement('strong');
            numeroDia.textContent = String(dia);
            celdaDia.append(diaSemana, numeroDia);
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
                const clases = ['schedule-hour', `schedule-hour--${claseEstado}`];
                if (hora > 0 && hora % 6 === 0) clases.push('schedule-hour--divider');
                if (alterna) clases.push('schedule-row--alt');
                const celdaHora = crearCelda(clases.join(' '));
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
    document.getElementById('room-month-today')?.addEventListener('click', () => {
        const actual = new Date();
        const mismoMes = anio === actual.getFullYear() && mes === actual.getMonth() + 1;
        anio = actual.getFullYear();
        mes = actual.getMonth() + 1;
        if (!mismoMes) cargarOcupacion(true);
    });
})();
