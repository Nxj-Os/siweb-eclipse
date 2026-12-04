(() => {
    'use strict';

    // Modal flotante de confirmación (rojo) compartido por el portal del empleado.
    // Uso: await window.confirmarFlotante({ titulo, mensaje, aceptar, cancelar })
    window.confirmarFlotante = function confirmarFlotante(opciones) {
        const {
            titulo = '¿Confirmar acción?',
            mensaje = '',
            detalle = '',
            aceptar = 'Sí, continuar',
            cancelar = 'Cancelar'
        } = opciones || {};

        document.querySelector('.notice-confirm')?.remove();

        return new Promise((resolver) => {
            const capa = document.createElement('div');
            capa.className = 'notice-confirm';
            capa.setAttribute('role', 'alertdialog');
            capa.setAttribute('aria-modal', 'true');
            capa.setAttribute('aria-labelledby', 'notice-confirm-titulo');
            capa.innerHTML =
                '<div class="notice-confirm__panel">'
                + '<span class="notice-confirm__icon" aria-hidden="true">!</span>'
                + '<h3 id="notice-confirm-titulo"></h3>'
                + (detalle ? '<p class="notice-confirm__aviso"></p>' : '')
                + (mensaje ? '<p class="notice-confirm__texto"></p>' : '')
                + '<div class="notice-confirm__acciones">'
                + '<button type="button" class="notice-confirm__cancelar"></button>'
                + '<button type="button" class="notice-confirm__aceptar"></button>'
                + '</div></div>';

            capa.querySelector('#notice-confirm-titulo').textContent = titulo;
            if (detalle) capa.querySelector('.notice-confirm__aviso').textContent = detalle;
            if (mensaje) capa.querySelector('.notice-confirm__texto').textContent = mensaje;
            capa.querySelector('.notice-confirm__cancelar').textContent = cancelar;
            capa.querySelector('.notice-confirm__aceptar').textContent = aceptar;

            document.body.appendChild(capa);

            let resuelto = false;
            const cerrar = (valor) => {
                if (resuelto) return;
                resuelto = true;
                document.removeEventListener('keydown', alTeclear);
                capa.classList.add('notice-confirm--leaving');
                window.setTimeout(() => capa.remove(), 160);
                resolver(valor);
            };
            const alTeclear = (evento) => {
                if (evento.key === 'Escape') {
                    evento.preventDefault();
                    cerrar(false);
                }
            };

            capa.querySelector('.notice-confirm__cancelar')
                .addEventListener('click', () => cerrar(false));
            capa.querySelector('.notice-confirm__aceptar')
                .addEventListener('click', () => cerrar(true));
            capa.addEventListener('click', (evento) => {
                if (evento.target === capa) cerrar(false);
            });
            document.addEventListener('keydown', alTeclear);
            capa.querySelector('.notice-confirm__aceptar').focus();
        });
    };
})();
