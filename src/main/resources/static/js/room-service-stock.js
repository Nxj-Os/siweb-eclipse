(() => {
    'use strict';
    const tbody = document.getElementById('stock-tbody');
    const aviso = document.getElementById('stock-aviso');
    if (!tbody) return;

    const esc = (valor) => String(valor ?? '').replace(/[&<>"']/g, (c) =>
        ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
    const csrf = () => document.querySelector('input[name="_csrf"]')?.value || '';

    function mensaje(texto) {
        if (aviso) aviso.textContent = texto;
    }

    function estadoStock(producto) {
        if (producto.agotado) return '<span class="status warn">Agotado</span>';
        if (producto.stockBajo) return '<span class="status warn">Stock bajo</span>';
        return '<span class="status ok">Disponible</span>';
    }

    async function cargar() {
        try {
            const respuesta = await fetch('/empleado/api/roomservice/stock', {
                headers: { Accept: 'application/json' },
                credentials: 'same-origin',
                cache: 'no-store'
            });
            if (!respuesta.ok) throw new Error('HTTP ' + respuesta.status);
            const productos = await respuesta.json();
            if (!productos.length) {
                tbody.innerHTML = '<tr><td colspan="5">No hay productos en la carta.</td></tr>';
                return;
            }
            tbody.innerHTML = productos.map((producto) => '<tr>'
                + '<td data-label="Producto"><b>' + esc(producto.nombre) + '</b></td>'
                + '<td data-label="Categoría">' + esc(producto.categoria) + '</td>'
                + '<td data-label="Precio">S/ ' + esc(Number(producto.precio).toFixed(2)) + '</td>'
                + '<td data-label="Stock"><div class="rs-stock">'
                + '<input type="number" min="0" max="100000" step="1" value="'
                + esc(producto.stockDisponible) + '" data-stock-id="' + esc(producto.idProducto) + '">'
                + '<span>' + estadoStock(producto) + '</span>'
                + '</div></td>'
                + '<td data-label="Acción"><button type="button" data-guardar-stock="' + esc(producto.idProducto)
                + '">Guardar</button></td>'
                + '</tr>').join('');
            mensaje('');
        } catch (error) {
            tbody.innerHTML = '<tr><td colspan="5">No se pudo cargar el stock. '
                + 'Verifica la conexión y los permisos.</td></tr>';
            console.error('Stock room service:', error);
        }
    }

    async function guardar(boton) {
        const id = boton.dataset.guardarStock;
        const fila = boton.closest('tr');
        const entrada = fila?.querySelector('input[data-stock-id]');
        const valor = Number(entrada?.value);
        if (!Number.isInteger(valor) || valor < 0) {
            mensaje('Ingresa una cantidad entera mayor o igual a cero.');
            entrada?.focus();
            return;
        }
        boton.disabled = true;
        try {
            const respuesta = await fetch('/empleado/api/roomservice/stock/' + id, {
                method: 'PATCH',
                headers: {
                    'Content-Type': 'application/json',
                    Accept: 'application/json',
                    'X-CSRF-TOKEN': csrf()
                },
                credentials: 'same-origin',
                body: JSON.stringify({ stockDisponible: valor })
            });
            const datos = await respuesta.json().catch(() => ({}));
            if (!respuesta.ok) {
                const detalle = datos.detalles?.stockDisponible || datos.mensaje
                    || 'Error al actualizar el stock.';
                mensaje(detalle);
                return;
            }
            mensaje('Stock de ' + datos.nombre + ' actualizado a ' + datos.stockDisponible + '.');
            await cargar();
        } catch (error) {
            mensaje('No se pudo contactar con el servidor.');
            console.error('Stock room service:', error);
        } finally {
            boton.disabled = false;
        }
    }

    document.addEventListener('click', (evento) => {
        const boton = evento.target.closest('button[data-guardar-stock]');
        if (boton) {
            guardar(boton);
        }
    });

    cargar();
})();
