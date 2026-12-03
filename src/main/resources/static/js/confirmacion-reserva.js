(() => {
    'use strict';

    const tarjeta = document.getElementById('reservation-confirmation');
    const enlaceRoomService = document.getElementById('room-service-action');
    const enlaceExtension = document.getElementById('extension-action');
    const estadoListo = document.getElementById('room-service-ready');
    const textoEstado = document.getElementById('reservation-status-copy');
    const etiquetaEstado = document.getElementById('reservation-status-pill');
    const seccionQr = document.getElementById('reservation-qr');
    if (!tarjeta || !enlaceRoomService || !estadoListo) return;

    const reservaId = encodeURIComponent(tarjeta.dataset.reservaId);
    const esperandoValidacion = tarjeta.dataset.esperandoValidacion === 'true';
    let estadoActual = tarjeta.dataset.estado;
    if (estadoActual !== 'CONFIRMADA'
        && !(estadoActual === 'PENDIENTE_PAGO' && esperandoValidacion)) return;

    let consultando = false;
    const estadosPill = ['pendiente_pago', 'confirmada', 'checked_in', 'cancelada', 'expirada'];

    function actualizarPill(estado, texto) {
        if (!etiquetaEstado) return;
        etiquetaEstado.textContent = texto;
        estadosPill.forEach(nombre => etiquetaEstado.classList.remove(`status-pill--${nombre}`));
        etiquetaEstado.classList.add(`status-pill--${estado.toLowerCase()}`);
    }

    function mostrarQr() {
        if (!seccionQr) return;
        let imagen = document.getElementById('reservation-qr-image');
        if (!imagen) {
            imagen = document.createElement('img');
            imagen.id = 'reservation-qr-image';
            imagen.className = 'reservation-qr';
            imagen.alt = 'Código QR de la reserva';
            imagen.src = `/cliente/reservas/${reservaId}/qr`;
            seccionQr.insertBefore(imagen, seccionQr.querySelector('p'));
        }
        seccionQr.hidden = false;
    }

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
            if (datos.qrDisponible) mostrarQr();

            if (datos.estado === 'CONFIRMADA') {
                if (estadoActual === 'PENDIENTE_PAGO') {
                    tarjeta.querySelector('h1').textContent = 'Pago validado y reserva confirmada';
                    actualizarPill('CONFIRMADA', 'Pago confirmado');
                }
                if (esperandoValidacion && textoEstado) {
                    textoEstado.textContent = datos.qrDisponible
                        ? 'Recepción validó el pago. Presenta este código QR al llegar para realizar el check-in.'
                        : 'Recepción validó el pago. Estamos preparando el código QR de tu reserva.';
                }
            } else if (datos.estado === 'CANCELADA' || datos.estado === 'EXPIRADA') {
                tarjeta.querySelector('h1').textContent =
                    datos.estado === 'CANCELADA' ? 'Solicitud cancelada' : 'Reserva expirada';
                if (textoEstado) {
                    textoEstado.textContent = datos.estado === 'CANCELADA'
                        ? 'La solicitud fue cancelada y no se realizará el check-in.'
                        : 'El tiempo para validar el pago terminó y la habitación volvió a estar disponible.';
                }
                actualizarPill(datos.estado,
                    datos.estado === 'CANCELADA' ? 'Cancelada' : 'Expirada');
                window.clearInterval(temporizador);
                return;
            }

            if (datos.estado === 'CHECKED_IN') {
                tarjeta.querySelector('h1').textContent = 'Check-in completado';
                if (textoEstado) {
                    textoEstado.textContent = enlaceExtension
                        ? 'Recepción registró tu check-in. Ya puedes pedir room service y solicitar tiempo extra.'
                        : 'Recepción registró tu check-in. Ya puedes pedir room service.';
                }
                actualizarPill('CHECKED_IN', 'Check-in realizado');
                enlaceRoomService.hidden = false;
                if (enlaceExtension) enlaceExtension.hidden = false;
                estadoListo.hidden = false;
                window.clearInterval(temporizador);
            } else if (datos.estado !== 'CONFIRMADA' && datos.estado !== 'PENDIENTE_PAGO') {
                window.clearInterval(temporizador);
            }
            estadoActual = datos.estado;
        } catch (error) {
            console.error('Estado de reserva:', error);
        } finally {
            consultando = false;
        }
    }

    const temporizador = window.setInterval(consultarEstado, 5000);
    consultarEstado();
})();
