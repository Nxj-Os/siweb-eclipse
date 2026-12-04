(() => {
    'use strict';
    const tbody = document.getElementById('checkouts-tbody');
    if (!tbody) return;
    const reservaFoco = new URLSearchParams(window.location.search).get('reserva');
    let focoAplicado = false;
    const vistaRapida = document.getElementById('checkout-quick-view');
    const accionVistaRapida = document.getElementById('checkout-quick-process');

    const esc = (valor) => String(valor ?? '').replace(/[&<>"']/g, (c) =>
        ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
    const csrf = () => document.querySelector('input[name="_csrf"]')?.value || '';
    const dialogo = (titulo, mensaje) => {
        const caja = document.getElementById('demo-dialog');
        const tituloEl = document.getElementById('demo-title');
        const mensajeEl = document.getElementById('demo-message');
        if (tituloEl) tituloEl.textContent = titulo;
        if (mensajeEl) mensajeEl.textContent = mensaje;
        caja?.showModal();
    };
    document.getElementById('close-dialog')?.addEventListener('click', () =>
        document.getElementById('demo-dialog')?.close());
    document.getElementById('checkout-quick-close')?.addEventListener('click', () =>
        vistaRapida?.close());

    const fecha = (iso) => {
        if (!iso) return '—';
        const fechaObj = new Date(iso);
        if (Number.isNaN(fechaObj.getTime())) return '—';
        return fechaObj.toLocaleString('es-PE', {
            day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit'
        });
    };

    function mostrarVistaRapida(salida) {
        document.getElementById('checkout-quick-title').textContent =
            'Check-out · suite ' + (salida.suite || '—');
        document.getElementById('checkout-quick-guest').textContent = salida.huesped || '—';
        document.getElementById('checkout-quick-suite').textContent = salida.suite || '—';
        document.getElementById('checkout-quick-type').textContent = salida.tipo || '—';
        document.getElementById('checkout-quick-start').textContent = fecha(salida.fechaInicio);
        document.getElementById('checkout-quick-end').textContent = fecha(salida.fechaFin);
        document.getElementById('checkout-quick-status').textContent =
            salida.estadoReserva === 'CHECKED_OUT' ? 'Check-out realizado'
                : salida.vencida ? 'Salida vencida' : 'En estadía';
        document.getElementById('checkout-quick-checkout').textContent =
            fecha(salida.fechaCheckOut);
        accionVistaRapida.hidden = !salida.puedeProcesar;
        accionVistaRapida.onclick = () => procesar(salida.reservaId, salida.suite);
        vistaRapida?.showModal();
    }

    async function mostrarDetalleReserva(reservaId) {
        try {
            const respuesta = await fetch('/empleado/api/checkout/'
                + encodeURIComponent(reservaId), {
                credentials: 'same-origin',
                cache: 'no-store'
            });
            if (!respuesta.ok) throw new Error('HTTP ' + respuesta.status);
            mostrarVistaRapida(await respuesta.json());
        } catch (error) {
            dialogo('No se pudo abrir la estadía',
                'Verifica que la reserva siga disponible para consulta.');
            console.error('Detalle de check-out:', error);
        }
    }

    async function cargar() {
        try {
            const respuesta = await fetch('/empleado/api/checkout',
                { credentials: 'same-origin', cache: 'no-store' });
            if (!respuesta.ok) throw new Error('HTTP ' + respuesta.status);
            const datos = await respuesta.json();
            document.getElementById('metric-salidas').textContent = datos.resumen.salidas;
            document.getElementById('metric-vencidas').textContent = datos.resumen.vencidas;
            document.getElementById('metric-en-estadia').textContent = datos.resumen.enEstadia;
            const salidas = datos.salidas || [];
            if (!salidas.length) {
                tbody.innerHTML = '<tr><td colspan="7">No hay estadías en curso.</td></tr>';
                if (!focoAplicado && reservaFoco) {
                    focoAplicado = true;
                    await mostrarDetalleReserva(reservaFoco);
                }
                return;
            }
            tbody.replaceChildren();
            for (const salida of salidas) {
                const tr = document.createElement('tr');
                if (reservaFoco && String(salida.reservaId) === reservaFoco) {
                    tr.classList.add('is-focus');
                }
                tr.dataset.search = [salida.suite, salida.huesped, salida.tipo]
                    .join(' ').toLowerCase();
                tr.innerHTML = '<td>' + esc(salida.suite) + '</td>'
                    + '<td>' + esc(salida.huesped) + '</td>'
                    + '<td>' + esc(salida.tipo) + '</td>'
                    + '<td>' + esc(fecha(salida.fechaInicio)) + '</td>'
                    + '<td>' + esc(fecha(salida.fechaFin)) + '</td>'
                    + '<td><span class="status ' + (salida.vencida ? 'warn' : 'busy') + '">'
                    + (salida.vencida ? 'Vencida' : 'En estadía') + '</span></td>';
                const celda = document.createElement('td');
                const boton = document.createElement('button');
                boton.type = 'button';
                boton.textContent = 'Procesar salida';
                boton.addEventListener('click', () => procesar(salida.reservaId, salida.suite));
                celda.append(boton);
                tr.append(celda);
                tbody.append(tr);
            }
            if (!focoAplicado && reservaFoco) {
                const salidaFoco = salidas.find(salida =>
                    String(salida.reservaId) === reservaFoco);
                const foco = tbody.querySelector('tr.is-focus');
                focoAplicado = true;
                if (salidaFoco) {
                    if (foco) {
                        foco.scrollIntoView({ block: 'center' });
                    }
                    mostrarVistaRapida({
                        ...salidaFoco,
                        estadoReserva: 'CHECKED_IN',
                        puedeProcesar: true
                    });
                } else {
                    await mostrarDetalleReserva(reservaFoco);
                }
            }
        } catch (error) {
            tbody.innerHTML = '<tr><td colspan="7">No se pudieron cargar las salidas. '
                + 'Verifica la conexión y los permisos.</td></tr>';
            console.error('Check-out:', error);
        }
    }

    async function procesar(id, suite) {
        const confirmado = await window.confirmarFlotante({
            titulo: '¿Confirmar check-out?',
            detalle: 'Suite ' + suite,
            mensaje: 'La suite quedará en limpieza y se creará la orden de turno correspondiente.',
            aceptar: 'Sí, procesar salida',
            cancelar: 'Cancelar'
        });
        if (!confirmado) return;
        try {
            const respuesta = await fetch('/empleado/api/checkout/' + id, {
                method: 'POST',
                headers: { 'X-CSRF-TOKEN': csrf() },
                credentials: 'same-origin'
            });
            const datos = await respuesta.json().catch(() => ({}));
            if (!respuesta.ok) {
                vistaRapida?.close();
                dialogo('No se pudo procesar',
                    datos.mensaje || 'Error al procesar la salida.');
                return;
            }
            vistaRapida?.close();
            dialogo('Check-out procesado',
                'Suite ' + datos.suite + ' · ' + datos.estado
                + '. Se creó la orden de limpieza.');
            cargar();
        } catch (error) {
            vistaRapida?.close();
            dialogo('Sin conexión', 'No se pudo contactar con el servidor.');
            console.error('Check-out:', error);
        }
    }

    document.querySelector('[data-filter="checkouts"]')?.addEventListener('input', (evento) => {
        const consulta = evento.target.value.toLowerCase().trim();
        tbody.querySelectorAll('tr[data-search]').forEach((fila) => {
            fila.hidden = !fila.dataset.search.includes(consulta);
        });
    });

    cargar();
})();
