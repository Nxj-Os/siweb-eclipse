(() => {
    'use strict';

    // Tablero de novedades del portal de empleados: reservas web + comandas
    // de room service en el mismo panel, refrescado en vivo.
    const aside = document.querySelector('.notifications');
    if (!aside) return;

    // Le avisa al demo del rack que este bloque ya no es contenido de prueba.
    aside.dataset.realtime = '1';

    const CLAVE_OCULTAS = 'portal-notificaciones-ocultas';
    const MAX_OCULTAS = 80;

    const ICONOS = {
        RESERVA: '<path d="M7 3.75h7l4 4v12.5H7a2 2 0 0 1-2-2v-12.5a2 2 0 0 1 2-2Z"/><path d="M14 3.75v4h4M8.5 12h7M8.5 15.5h7"/>',
        CHECK_IN: '<circle cx="12" cy="12" r="8.5"/><path d="m8.5 12 2.3 2.3 4.8-5"/>',
        CHECKOUT: '<path d="M7 3.75h10v16.5l-5-2.8-5 2.8V3.75Z"/><path d="M9.5 8.5h5M9.5 12h5"/>',
        COMANDA: '<path d="M5 8h14l-1 12H6L5 8Z"/><path d="M9 8V6a3 3 0 0 1 6 0v2M9 12v4M15 12v4"/>',
        LIMPIEZA: '<path d="m4 18 9-9M10 6l3 3M3.5 19.5l2 1 3-3-3-3-3 3 1 2ZM14 5l2-2 5 5-2 2"/>',
        AVERIA: '<path d="M14.5 6.5a4 4 0 0 0-5.3 5.3l-5.7 5.7a2 2 0 0 0 2.8 2.8l5.7-5.7a4 4 0 0 0 5.3-5.3l-2.5 2.5-2.8-2.8 2.5-2.5Z"/>',
        PAGO: '<rect x="3.5" y="5.5" width="17" height="13" rx="2"/><path d="M3.5 9.5h17M7 14.5h3"/>',
        ALERTA: '<path d="M12 3.5 2.8 20h18.4L12 3.5Z"/><path d="M12 9v5M12 17.2v.1"/>',
        INFO: '<circle cx="12" cy="12" r="8.5"/><path d="M12 11v5M12 8h.01"/>'
    };
    const ETIQUETA_RESUMEN = {
        reservasNuevas: 'reserva(s) pendiente(s)',
        pendientesCheckIn: 'confirmada(s) por check-in',
        reservasEnCurso: 'estadía(s) en curso',
        comandasActivas: 'comanda(s) activa(s)',
        limpiezasActivas: 'limpieza(s) activa(s)',
        averiasAbiertas: 'avería(s) abierta(s)'
    };

    const esc = (v) => String(v == null ? '' : v)
        .replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

    function enlaceSeguro(valor) {
        return typeof valor === 'string' && valor.startsWith('/') && !valor.startsWith('//')
            ? valor : null;
    }

    function leerOcultas() {
        try {
            const crudo = sessionStorage.getItem(CLAVE_OCULTAS);
            const lista = crudo ? JSON.parse(crudo) : [];
            return Array.isArray(lista) ? lista.filter((id) => typeof id === 'string' && id) : [];
        } catch (error) {
            return [];
        }
    }

    function guardarOcultas(lista) {
        try {
            sessionStorage.setItem(CLAVE_OCULTAS, JSON.stringify(lista.slice(-MAX_OCULTAS)));
        } catch (error) {
            /* sin storage: solo se oculta en esta pintada */
        }
    }

    function ocultarNotificacion(id) {
        const lista = leerOcultas();
        if (!lista.includes(id)) {
            lista.push(id);
            guardarOcultas(lista);
        }
    }

    function parseFecha(valor) {
        if (!valor) return null;
        if (Array.isArray(valor)) {
            return new Date(valor[0], (valor[1] || 1) - 1, valor[2] || 1,
                valor[3] || 0, valor[4] || 0, valor[5] || 0);
        }
        const fecha = new Date(valor);
        return isNaN(fecha.getTime()) ? null : fecha;
    }

    function relativa(valor) {
        const fecha = parseFecha(valor);
        if (!fecha) return '—';
        const minutos = Math.round((Date.now() - fecha.getTime()) / 60000);
        if (minutos < 1) return 'Ahora';
        if (minutos < 60) return 'Hace ' + minutos + ' min';
        const horas = Math.round(minutos / 60);
        if (horas < 24) return 'Hace ' + horas + ' h';
        return fecha.toLocaleDateString('es-PE', { day: '2-digit', month: '2-digit' });
    }

    function resumenTexto(resumen) {
        if (!resumen) return 'Actividad del área en vivo';
        return Object.keys(resumen)
            .map((clave) => (resumen[clave] > 0 ? resumen[clave] + ' ' + (ETIQUETA_RESUMEN[clave] || clave) : null))
            .filter(Boolean)
            .join(' · ') || 'Sin novedades por ahora';
    }

    function icono(tipo) {
        const dibujo = ICONOS[tipo] || ICONOS.INFO;
        return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" '
            + 'stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" '
            + 'aria-hidden="true" focusable="false">' + dibujo + '</svg>';
    }

    function tarjetaAviso(aviso) {
        const tipo = Object.prototype.hasOwnProperty.call(ICONOS, aviso.tipo)
            ? aviso.tipo.toLowerCase().replace('_', '-') : 'info';
        const enlace = enlaceSeguro(aviso.enlace);
        const id = typeof aviso.id === 'string' && aviso.id ? aviso.id : '';
        return '<article class="notice notice--' + tipo + '" data-id="' + esc(id) + '">'
            + '<div class="notice__heading"><span class="notice-icon">'
            + icono(aviso.tipo) + '</span><b>' + esc(aviso.titulo) + '</b>'
            + (id ? '<button type="button" class="notice-dismiss" data-dismiss="' + esc(id)
                + '" title="Ocultar notificación" aria-label="Ocultar notificación: '
                + esc(aviso.titulo) + '">&times;</button>' : '')
            + '</div>'
            + '<p class="notice__detail">' + esc(aviso.detalle) + '</p>'
            + '<div class="notice__footer"><small>' + esc(relativa(aviso.fecha)) + '</small>'
            + (enlace ? '<a class="notice-link" href="' + esc(enlace) + '">Revisar</a>' : '')
            + '</div></article>';
    }

    function pintar(datos) {
        const avisos = Array.isArray(datos.notificaciones) ? datos.notificaciones : [];
        const ocultas = new Set(leerOcultas());
        const visibles = avisos.filter((aviso) => !(aviso.id && ocultas.has(aviso.id)));
        const cuerpo = visibles.length
            ? visibles.map(tarjetaAviso).join('')
            : '<div class="notice notice--empty"><span class="notice-icon">'
                + icono('INFO') + '</span><div><b>Sin novedades</b>'
                + '<p class="notice__detail">No hay tareas pendientes por ahora.</p>'
                + '</div></div>';

        aside.innerHTML = '<div class="notification-feed">'
            + '<div class="notification-heading"><span class="notification-kicker">ACTIVIDAD EN VIVO</span>'
            + '<h2>Notificaciones</h2><p>' + esc(resumenTexto(datos.resumen)) + '</p></div>'
            + '<div class="notification-list">' + cuerpo + '</div></div>';

        aside.querySelectorAll('button.notice-dismiss').forEach((boton) => {
            boton.addEventListener('click', () => {
                const id = boton.getAttribute('data-dismiss');
                if (!id) return;
                pedirConfirmacion(avisoDeBoton(boton), () => {
                    ocultarNotificacion(id);
                    const tarjeta = boton.closest('.notice');
                    if (tarjeta) tarjeta.remove();
                    const lista = aside.querySelector('.notification-list');
                    if (lista && !lista.querySelector('.notice')) {
                        lista.innerHTML = '<div class="notice notice--empty"><span class="notice-icon">'
                            + icono('INFO') + '</span><div><b>Sin novedades</b>'
                            + '<p class="notice__detail">No hay tareas pendientes por ahora.</p>'
                            + '</div></div>';
                    }
                });
            });
        });
    }

    function avisoDeBoton(boton) {
        const tarjeta = boton.closest('.notice');
        return tarjeta ? (tarjeta.querySelector('b')?.textContent || '') : '';
    }

    function pedirConfirmacion(titulo, onConfirmar) {
        document.querySelector('.notice-confirm')?.remove();
        const capa = document.createElement('div');
        capa.className = 'notice-confirm';
        capa.setAttribute('role', 'alertdialog');
        capa.setAttribute('aria-modal', 'true');
        capa.setAttribute('aria-labelledby', 'notice-confirm-titulo');
        capa.innerHTML =
            '<div class="notice-confirm__panel">'
            + '<span class="notice-confirm__icon" aria-hidden="true">!</span>'
            + '<h3 id="notice-confirm-titulo">¿Ya ejecutaste este aviso?</h3>'
            + (titulo ? '<p class="notice-confirm__aviso"></p>' : '')
            + '<p class="notice-confirm__texto">Se ocultará de la lista para no acumular notificaciones. '
            + 'Si vuelve a haber novedad con el mismo aviso, puede reaparecer.</p>'
            + '<div class="notice-confirm__acciones">'
            + '<button type="button" class="notice-confirm__cancelar">Cancelar</button>'
            + '<button type="button" class="notice-confirm__aceptar">Sí, ocultar</button>'
            + "</div></div>";
        if (titulo) {
            capa.querySelector('.notice-confirm__aviso').textContent = titulo;
        }
        document.body.appendChild(capa);
        const cerrar = () => {
            capa.classList.add('notice-confirm--leaving');
            window.setTimeout(() => capa.remove(), 160);
            document.removeEventListener('keydown', alTeclear);
        };
        const alTeclear = (evento) => {
            if (evento.key === 'Escape') {
                evento.preventDefault();
                cerrar();
            }
        };
        capa.querySelector('.notice-confirm__cancelar').addEventListener('click', cerrar);
        capa.querySelector('.notice-confirm__aceptar').addEventListener('click', () => {
            cerrar();
            onConfirmar();
        });
        capa.addEventListener('click', (evento) => {
            if (evento.target === capa) cerrar();
        });
        document.addEventListener('keydown', alTeclear);
        capa.querySelector('.notice-confirm__aceptar').focus();
    }

    function pintarError(mensaje) {
        aside.innerHTML = '<div class="notification-feed">'
            + '<div class="notification-heading"><span class="notification-kicker">ACTIVIDAD EN VIVO</span>'
            + '<h2>Notificaciones</h2><p>No se pudieron cargar las novedades</p></div>'
            + '<article class="notice notice--error"><div class="notice__heading">'
            + '<span class="notice-icon">' + icono('ALERTA') + '</span><b>'
            + esc(mensaje) + '</b></div><p class="notice__detail">'
            + 'Revisa tu sesión de empleado o inténtalo nuevamente.</p></article></div>';
    }

    async function cargar() {
        try {
            const respuesta = await fetch('/api/empleado/novedades', {
                headers: { Accept: 'application/json' },
                credentials: 'same-origin'
            });
            if (!respuesta.ok) {
                pintarError(respuesta.status === 401 ? 'Sesión expirada'
                    : respuesta.status === 403 ? 'Sin permisos para este panel'
                        : 'Error ' + respuesta.status);
                return;
            }
            pintar(await respuesta.json());
        } catch (error) {
            pintarError(error && error.message ? error.message : 'Sin conexión');
        }
    }

    cargar();
    setInterval(cargar, 20000);
})();
