(() => {
    'use strict';
    const lista = document.getElementById('limpieza-lista');
    if (!lista) return;
    const ordenFoco = new URLSearchParams(window.location.search).get('orden');
    const confirmacion = document.getElementById('limpieza-confirmacion');
    const confirmar = document.getElementById('confirmar-limpieza');
    const cancelar = document.getElementById('cancelar-limpieza');
    let transicionPendiente = null;
    let focoAplicado = false;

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
    cancelar?.addEventListener('click', () => confirmacion?.close());

    confirmar?.addEventListener('click', async () => {
        if (!transicionPendiente) return;
        const botonOriginal = confirmar.textContent;
        confirmar.disabled = true;
        cancelar.disabled = true;
        confirmar.textContent = 'Actualizando…';
        const { id, suite, estado } = transicionPendiente;
        confirmacion?.close();
        transicionPendiente = null;
        try {
            await transicionar(id, suite, estado);
        } finally {
            confirmar.disabled = false;
            cancelar.disabled = false;
            confirmar.textContent = botonOriginal;
        }
    });

    confirmacion?.addEventListener('click', (evento) => {
        if (evento.target === confirmacion) confirmacion.close();
    });

    const fecha = (iso) => {
        if (!iso) return null;
        const fechaObj = new Date(iso);
        if (Number.isNaN(fechaObj.getTime())) return null;
        return fechaObj.toLocaleString('es-PE', {
            day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit'
        });
    };

    const claseEstado = (estado) => estado === 'PENDIENTE' ? 'warn'
        : estado === 'EN_CURSO' ? 'busy' : 'ok';

    async function cargar() {
        try {
            const respuesta = await fetch('/empleado/api/limpieza',
                { credentials: 'same-origin', cache: 'no-store' });
            if (!respuesta.ok) throw new Error('HTTP ' + respuesta.status);
            const datos = await respuesta.json();
            document.getElementById('metric-pendientes').textContent = datos.resumen.pendientes;
            document.getElementById('metric-en-curso').textContent = datos.resumen.enCurso;
            document.getElementById('metric-finalizadas').textContent = datos.resumen.finalizadasHoy;
            const ordenes = datos.ordenes || [];
            if (!ordenes.length) {
                mostrarEstadoVacio();
                return;
            }
            lista.replaceChildren();
            for (const orden of ordenes) {
                const articulo = document.createElement('article');
                articulo.className = 'cleaning-order-card';
                if (ordenFoco && String(orden.ordenId) === ordenFoco) {
                    articulo.classList.add('is-focus');
                }

                const icono = document.createElement('span');
                icono.className = 'cleaning-order-card__icon';
                icono.setAttribute('aria-hidden', 'true');
                icono.textContent = '✦';

                const info = document.createElement('div');
                info.className = 'cleaning-order-card__info';
                const titulo = document.createElement('h3');
                titulo.textContent = 'Habitación ' + orden.suite;
                const detalle = document.createElement('p');
                detalle.className = 'cleaning-order-card__meta';
                const creada = fecha(orden.fechaCreacion);
                const texto = ['Orden creada ' + (creada || '—'),
                    orden.creadoPor ? 'por ' + orden.creadoPor : null,
                    orden.reservaId ? 'reserva #' + orden.reservaId : null]
                    .filter(Boolean).join(' · ');
                detalle.textContent = texto;
                info.append(titulo, detalle);

                const estado = document.createElement('span');
                estado.className = 'status cleaning-order-card__status ' + claseEstado(orden.estado);
                estado.textContent = orden.estadoEtiqueta || orden.estado;

                const boton = document.createElement('button');
                boton.type = 'button';
                boton.className = 'cleaning-order-card__action';
                boton.textContent = orden.estado === 'PENDIENTE'
                    ? 'Iniciar limpieza' : 'Finalizar limpieza';
                boton.addEventListener('click', () =>
                    solicitarTransicion(orden.ordenId, orden.suite, orden.estado));

                const acciones = document.createElement('div');
                acciones.className = 'cleaning-order-card__actions';
                acciones.append(estado, boton);
                articulo.append(icono, info, acciones);
                lista.append(articulo);
            }
            if (!focoAplicado && ordenFoco) {
                const foco = lista.querySelector('article.is-focus');
                if (foco) {
                    foco.scrollIntoView({ block: 'center' });
                    focoAplicado = true;
                }
            }
        } catch (error) {
            mostrarEstadoVacio('No pudimos cargar las órdenes',
                'Verifica tu conexión y tus permisos e inténtalo nuevamente.', true);
            console.error('Limpieza:', error);
        }
    }

    function mostrarEstadoVacio(titulo = 'Todo está al día',
                                mensaje = 'Cuando una suite necesite limpieza, su orden aparecerá aquí.',
                                error = false) {
        const estado = document.createElement('div');
        estado.className = 'cleaning-empty' + (error ? ' cleaning-empty--error' : '');
        const icono = document.createElement('span');
        icono.className = 'cleaning-empty__icon';
        icono.setAttribute('aria-hidden', 'true');
        icono.textContent = error ? '!' : '✓';
        const encabezado = document.createElement('h3');
        encabezado.textContent = titulo;
        const descripcion = document.createElement('p');
        descripcion.textContent = mensaje;
        estado.append(icono, encabezado, descripcion);
        lista.replaceChildren(estado);
    }

    function solicitarTransicion(id, suite, estado) {
        const finalizar = estado !== 'PENDIENTE';
        document.getElementById('limpieza-confirmacion-titulo').textContent =
            finalizar ? '¿Suite lista para recepción?' : '¿Iniciar esta limpieza?';
        document.getElementById('limpieza-confirmacion-mensaje').textContent = finalizar
            ? 'Confirma cuando la habitación esté lista. Volverá al rack, salvo que tenga una avería abierta.'
            : 'Al iniciar, la orden pasará a En proceso y la suite seguirá bloqueada para huéspedes.';
        document.getElementById('limpieza-confirmacion-suite').textContent =
            'Suite ' + suite;
        confirmar.textContent = finalizar ? 'Finalizar limpieza' : 'Sí, iniciar';
        transicionPendiente = { id, suite, estado };
        confirmacion?.showModal();
    }

    async function transicionar(id, suite, estado) {
        const finalizar = estado !== 'PENDIENTE';
        try {
            const respuesta = await fetch('/empleado/api/limpieza/' + id
                + (finalizar ? '/finalizar' : '/iniciar'), {
                method: 'POST',
                headers: { 'X-CSRF-TOKEN': csrf() },
                credentials: 'same-origin'
            });
            const datos = await respuesta.json().catch(() => ({}));
            if (!respuesta.ok) {
                dialogo('No se pudo actualizar',
                    datos.mensaje || 'Error al actualizar la orden.');
                return;
            }
            dialogo(finalizar ? 'Limpieza finalizada' : 'Limpieza iniciada',
                'Habitación ' + datos.suite + ' · ' + (datos.estadoEtiqueta || datos.estado));
            cargar();
        } catch (error) {
            dialogo('Sin conexión', 'No se pudo contactar con el servidor.');
            console.error('Limpieza:', error);
        }
    }

    cargar();
    window.setInterval(() => {
        if (!document.hidden) cargar();
    }, 30000);
})();
