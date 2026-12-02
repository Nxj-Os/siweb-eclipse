(() => {
    'use strict';
    const MESES = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
        'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre'];
    const DIAS = ['dom', 'lun', 'mar', 'mié', 'jue', 'vie', 'sáb'];
    const ETIQUETA = { LIBRE: 'Libre', OCUPADA: 'Ocupada', LIMPIEZA: 'En limpieza', AVERIA: 'Sin servicio' };

    const grid = document.getElementById('cal-grid');
    const etiqueta = document.getElementById('cal-label');
    const botonAnterior = document.getElementById('cal-prev');
    const botonSiguiente = document.getElementById('cal-next');
    if (!grid) return;

    const ahora = new Date();
    let anio = ahora.getFullYear();
    let mes = ahora.getMonth() + 1;
    let cargando = false;
    const reservaFoco = new URLSearchParams(window.location.search).get('reserva');
    let focoAplicado = false;

    const celda = (clase, contenido) => {
        const c = document.createElement('div');
        c.className = clase;
        if (contenido !== undefined) c.textContent = contenido;
        return c;
    };

    function render(datos) {
        const dias = datos.dias;
        const hoy = datos.hoy ? datos.hoy.split('-').map(Number) : null;
        const esHoy = (d) => hoy && hoy[0] === datos.anio && hoy[1] === datos.mes && hoy[2] === d;
        grid.replaceChildren();
        grid.style.gridTemplateColumns = `minmax(120px, 1.5fr) repeat(${dias}, minmax(28px, 1fr))`;
        grid.appendChild(celda('cal-celda cal-esquina', 'Suite'));
        for (let d = 1; d <= dias; d++) {
            const fecha = new Date(datos.anio, datos.mes - 1, d);
            const head = celda('cal-celda cal-dia' + (esHoy(d) ? ' is-hoy' : ''), String(d));
            head.title = `${d} de ${MESES[datos.mes - 1]} de ${datos.anio}`;
            const letra = document.createElement('small');
            letra.textContent = DIAS[fecha.getDay()];
            head.appendChild(letra);
            grid.appendChild(head);
        }
        for (const fila of datos.habitaciones) {
            const etiquetaFila = celda('cal-celda cal-suite');
            const numero = document.createElement('strong');
            numero.textContent = 'Suite ' + fila.numero;
            const tipo = document.createElement('small');
            tipo.textContent = fila.tipo + (fila.estadoRack ? ' · ' + fila.estadoRack : '');
            etiquetaFila.append(numero, tipo);
            grid.appendChild(etiquetaFila);
            for (const dia of fila.dias) {
                const clase = dia.estado === 'OCUPADA' ? 'ocupada'
                    : dia.estado === 'LIBRE' ? 'libre'
                        : dia.estado === 'AVERIA' ? 'averia' : 'aviso';
                const c = celda(`cal-celda cal-c ${clase}` + (esHoy(dia.dia) ? ' is-hoy' : ''));
                if (reservaFoco && String(dia.reservaId) === reservaFoco) {
                    c.classList.add('is-focus');
                }
                c.dataset.search = [fila.numero, fila.tipo, dia.estado, dia.huesped || '']
                    .filter(Boolean).join(' ').toLowerCase();
                c.title = `Suite ${fila.numero} · ${dia.dia} ${MESES[datos.mes - 1]} · ` +
                    `${ETIQUETA[dia.estado] || dia.estado}` +
                    (dia.huesped ? ` · ${dia.huesped}` : '') +
                    (dia.reservaId ? ` (reserva #${dia.reservaId})` : '');
                grid.appendChild(c);
            }
        }
        if (!datos.habitaciones.length) {
            grid.replaceChildren();
            grid.style.gridTemplateColumns = '1fr';
            grid.appendChild(celda('cal-vacio', 'No hay habitaciones registradas.'));
        }
        etiqueta.textContent = `${MESES[datos.mes - 1]} ${datos.anio}`;
        if (!focoAplicado && reservaFoco) {
            const foco = grid.querySelector('.is-focus');
            if (foco) {
                foco.scrollIntoView({ block: 'center', inline: 'center' });
                focoAplicado = true;
            }
        }
    }

    async function cargar() {
        if (cargando) return;
        cargando = true;
        etiqueta.textContent = 'Cargando...';
        try {
            const respuesta = await fetch(
                `/empleado/api/habitaciones/calendario?anio=${anio}&mes=${mes}`,
                { credentials: 'same-origin', cache: 'no-store' });
            if (!respuesta.ok) throw new Error('HTTP ' + respuesta.status);
            render(await respuesta.json());
        } catch (error) {
            grid.replaceChildren();
            grid.style.gridTemplateColumns = '1fr';
            grid.appendChild(celda('cal-vacio',
                'No se pudo cargar el calendario. Verifica la conexión y los permisos.'));
            etiqueta.textContent = `${MESES[mes - 1]} ${anio}`;
            console.error('Calendario:', error);
        } finally {
            cargando = false;
        }
    }

    function mover(paso) {
        const fecha = new Date(anio, mes - 1 + paso, 1);
        anio = fecha.getFullYear();
        mes = fecha.getMonth() + 1;
        cargar();
    }

    botonAnterior?.addEventListener('click', () => mover(-1));
    botonSiguiente?.addEventListener('click', () => mover(1));
    cargar();
})();
