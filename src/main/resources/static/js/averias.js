(() => {
    'use strict';
    const lista = document.getElementById('averias-lista');
    const formulario = document.getElementById('averia-form');
    if (!lista || !formulario) return;
    const averiaFoco = new URLSearchParams(window.location.search).get('inc');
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
        if (!iso) return '—';
        const valor = new Date(iso);
        if (Number.isNaN(valor.getTime())) return '—';
        return valor.toLocaleString('es-PE', {
            day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit'
        });
    };

    const claseEstado = (estado) => estado === 'PENDIENTE' ? 'warn'
        : estado === 'EN_PROCESO' ? 'busy' : 'ok';

    async function cargarHabitaciones() {
        const select = document.getElementById('averia-habitacion');
        if (!select) return;
        try {
            const respuesta = await fetch('/empleado/api/habitaciones',
                { credentials: 'same-origin', cache: 'no-store' });
            if (!respuesta.ok) throw new Error('HTTP ' + respuesta.status);
            const habitaciones = await respuesta.json();
            select.replaceChildren();
            const inicial = document.createElement('option');
            inicial.value = '';
            inicial.textContent = 'Selecciona habitación';
            select.append(inicial);
            for (const habitacion of habitaciones) {
                const opcion = document.createElement('option');
                opcion.value = habitacion.id;
                opcion.textContent = habitacion.numero
                    + (habitacion.tipo ? ' · ' + habitacion.tipo : '');
                select.append(opcion);
            }
        } catch (error) {
            select.innerHTML = '<option value="">No se pudieron cargar las habitaciones</option>';
            console.error('Averías:', error);
        }
    }

    async function cargarAverias() {
        try {
            const respuesta = await fetch('/empleado/api/averias',
                { credentials: 'same-origin', cache: 'no-store' });
            if (!respuesta.ok) throw new Error('HTTP ' + respuesta.status);
            const datos = await respuesta.json();
            document.getElementById('metric-abiertas').textContent = datos.resumen.abiertas;
            document.getElementById('metric-en-proceso').textContent = datos.resumen.enProceso;
            document.getElementById('metric-resueltas').textContent = datos.resumen.resueltasHoy;
            pintar(datos.averias || []);
        } catch (error) {
            lista.innerHTML = '<p>No se pudieron cargar las incidencias. '
                + 'Verifica la conexión y los permisos.</p>';
            console.error('Averías:', error);
        }
    }

    function pintar(averias) {
        if (!averias.length) {
            lista.innerHTML = '<p>No hay incidencias registradas.</p>';
            return;
        }
        lista.replaceChildren();
        for (const averia of averias) {
            const articulo = document.createElement('article');
            if (averiaFoco && String(averia.id) === averiaFoco) {
                articulo.classList.add('is-focus');
            }
            const info = document.createElement('div');
            const titulo = document.createElement('h3');
            titulo.textContent = 'Hab. ' + averia.suite + ' · ' + averia.tipoEtiqueta;
            const detalle = document.createElement('p');
            detalle.textContent = averia.descripcion + ' · '
                + (averia.reportadoPor || 'empleado') + ' · ' + fecha(averia.fechaCreacion);
            info.append(titulo, detalle);

            const estado = document.createElement('span');
            estado.className = 'status ' + claseEstado(averia.estado);
            estado.textContent = averia.estadoEtiqueta || averia.estado;

            articulo.append(info, estado);
            if (averia.estado !== 'RESUELTA') {
                const boton = document.createElement('button');
                boton.type = 'button';
                boton.textContent = averia.estado === 'PENDIENTE' ? 'Atender' : 'Resolver';
                boton.addEventListener('click', () => avanzar(averia));
                articulo.append(boton);
            }
            lista.append(articulo);
        }
        if (!focoAplicado && averiaFoco) {
            const foco = lista.querySelector('article.is-focus');
            if (foco) {
                foco.scrollIntoView({ block: 'center' });
                focoAplicado = true;
            }
        }
    }

    async function avanzar(averia) {
        const accion = averia.estado === 'PENDIENTE' ? 'atender' : 'resolver';
        const texto = accion === 'atender'
            ? '¿Marcar la avería de la suite ' + averia.suite + ' como en proceso?'
            : '¿Marcar la avería de la suite ' + averia.suite + ' como resuelta?';
        if (!window.confirm(texto)) return;
        try {
            const respuesta = await fetch('/empleado/api/averias/' + averia.id + '/' + accion, {
                method: 'POST',
                headers: { 'X-CSRF-TOKEN': csrf() },
                credentials: 'same-origin'
            });
            const datos = await respuesta.json().catch(() => ({}));
            if (!respuesta.ok) {
                dialogo('No se pudo actualizar',
                    datos.mensaje || 'Error al actualizar la avería.');
                return;
            }
            dialogo('Avería actualizada',
                'Hab. ' + datos.suite + ' · ' + (datos.estadoEtiqueta || datos.estado));
            cargarAverias();
        } catch (error) {
            dialogo('Sin conexión', 'No se pudo contactar con el servidor.');
            console.error('Averías:', error);
        }
    }

    formulario.addEventListener('submit', async (evento) => {
        evento.preventDefault();
        if (!formulario.reportValidity()) return;
        const cuerpo = {
            habitacionId: Number(document.getElementById('averia-habitacion').value),
            tipo: document.getElementById('averia-tipo').value,
            descripcion: document.getElementById('averia-descripcion').value.trim()
        };
        try {
            const respuesta = await fetch('/empleado/api/averias', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    'X-CSRF-TOKEN': csrf()
                },
                credentials: 'same-origin',
                body: JSON.stringify(cuerpo)
            });
            const datos = await respuesta.json().catch(() => ({}));
            if (!respuesta.ok) {
                const detalle = datos.detalles?.descripcion || datos.mensaje
                    || 'Error al registrar la avería.';
                dialogo('No se pudo registrar', detalle);
                return;
            }
            formulario.reset();
            dialogo('Avería registrada',
                'Hab. ' + datos.suite + ' · ' + datos.tipoEtiqueta);
            cargarAverias();
        } catch (error) {
            dialogo('Sin conexión', 'No se pudo contactar con el servidor.');
            console.error('Averías:', error);
        }
    });

    cargarHabitaciones();
    cargarAverias();
})();
