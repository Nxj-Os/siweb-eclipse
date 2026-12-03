(() => {
    'use strict';

    const tarjeta = document.getElementById('reservation-confirmation');
    const enlaceRoomService = document.getElementById('room-service-action');
    const enlaceExtension = document.getElementById('extension-action');
    const estadoListo = document.getElementById('room-service-ready');
    if (!tarjeta || !enlaceRoomService || !estadoListo
        || tarjeta.dataset.estado !== 'CONFIRMADA') return;

    const reservaId = encodeURIComponent(tarjeta.dataset.reservaId);
    let consultando = false;

    async function consultarEstado() {
        if (consultando) return;
        consultando = true;
        try {
            const respuesta = await fetch(`/cliente/reservas/${reservaId}/estado`, {
                headers: { Accept: 'application/json' },
                credentials: 'same-origin',
                cache: 'no-store'
            });
            if (!respuesta.ok) throw new Error(`HTTP ${respuesta.status}`);
            const datos = await respuesta.json();
            tarjeta.dataset.estado = datos.estado;
            if (datos.estado === 'CHECKED_IN') {
                tarjeta.querySelector('h1').textContent = 'Check-in completado';
                const descripcion = document.getElementById('reservation-status-copy');
                if (descripcion) {
                    descripcion.textContent = enlaceExtension
                        ? 'Recepción registró tu check-in. Ya puedes pedir room service y solicitar tiempo extra.'
                        : 'Recepción registró tu check-in. Ya puedes pedir room service.';
                }
                const estado = tarjeta.querySelector('.status-pill');
                estado.textContent = 'Check-in realizado';
                estado.classList.remove('status-pill--confirmada');
                estado.classList.add('status-pill--checked_in');
                enlaceRoomService.hidden = false;
                if (enlaceExtension) enlaceExtension.hidden = false;
                estadoListo.hidden = false;
                window.clearInterval(temporizador);
            } else if (datos.estado !== 'CONFIRMADA') {
                window.clearInterval(temporizador);
            }
        } catch (error) {
            console.error('Estado de reserva:', error);
        } finally {
            consultando = false;
        }
    }

    const temporizador = window.setInterval(consultarEstado, 10000);
})();
