(() => {
    'use strict';
    const lista = document.getElementById('limpieza-lista');
    if (!lista) return;
    const ordenFoco = new URLSearchParams(window.location.search).get('orden');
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
                lista.innerHTML = '<p>No hay órdenes de limpieza pendientes.</p>';
                return;
            }
            lista.replaceChildren();
            for (const orden of ordenes) {
                const articulo = document.createElement('article');
                if (ordenFoco && String(orden.ordenId) === ordenFoco) {
                    articulo.classList.add('is-focus');
                }
                const info = document.createElement('div');
                const titulo = document.createElement('h3');
                titulo.textContent = 'Habitación ' + orden.suite;
                const detalle = document.createElement('p');
                const creada = fecha(orden.fechaCreacion);
                const texto = ['Creada ' + (creada || '—'),
                    orden.creadoPor ? 'por ' + orden.creadoPor : null,
                    orden.reservaId ? 'reserva #' + orden.reservaId : null]
                    .filter(Boolean).join(' · ');
                detalle.textContent = texto;
                info.append(titulo, detalle);

                const estado = document.createElement('span');
                estado.className = 'status ' + claseEstado(orden.estado);
                estado.textContent = orden.estadoEtiqueta || orden.estado;

                const boton = document.createElement('button');
                boton.type = 'button';
                boton.textContent = orden.estado === 'PENDIENTE' ? 'Iniciar' : 'Finalizar';
                boton.addEventListener('click', () =>
                    transicionar(orden.ordenId, orden.suite, orden.estado));

                articulo.append(info, estado, boton);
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
            lista.innerHTML = '<p>No se pudieron cargar las órdenes. '
                + 'Verifica la conexión y los permisos.</p>';
            console.error('Limpieza:', error);
        }
    }

    async function transicionar(id, suite, estado) {
        const finalizar = estado !== 'PENDIENTE';
        const confirmacion = finalizar
            ? '¿Finalizar la limpieza de la suite ' + suite + '? Volverá a quedar libre.'
            : '¿Iniciar la limpieza de la suite ' + suite + '?';
        if (!window.confirm(confirmacion)) return;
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
