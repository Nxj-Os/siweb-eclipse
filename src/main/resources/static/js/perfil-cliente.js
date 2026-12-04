(function () {
    'use strict';

    var BASE = '/api/auth/client';
    var seccionActual = 'info';

    function token() {
        var match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
        return match ? decodeURIComponent(match[1]) : '';
    }

    function json(url, opciones) {
        var opcionesFinales = Object.assign({
            credentials: 'same-origin',
            headers: { 'X-XSRF-TOKEN': token() }
        }, opciones || {});
        return fetch(url, opcionesFinales).then(function (respuesta) {
            return respuesta.json().catch(function () { return {}; }).then(function (cuerpo) {
                if (!respuesta.ok) {
                    var error = new Error(cuerpo.mensaje || 'No se pudo completar la operación');
                    error.detalles = cuerpo.detalles || {};
                    throw error;
                }
                return cuerpo;
            });
        });
    }

    function irA(seccion) {
        seccionActual = seccion;
        document.querySelectorAll('.perfil-panel').forEach(function (panel) {
            panel.hidden = panel.getAttribute('data-panel') !== seccion;
        });
        document.querySelectorAll('.perfil-menu__item').forEach(function (item) {
            item.classList.toggle('is-active', item.getAttribute('data-ir') === seccion);
        });
        window.scrollTo({ top: 0, behavior: 'smooth' });
    }

    document.addEventListener('click', function (evento) {
        var destino = evento.target.closest('[data-ir]');
        if (destino) {
            evento.preventDefault();
            irA(destino.getAttribute('data-ir'));
        }
    });

    /* ---------------- aviso ---------------- */
    function aviso(elemento, texto, esError) {
        if (!elemento) return;
        elemento.hidden = !texto;
        elemento.textContent = texto || '';
        elemento.classList.toggle('is-error', !!esError);
    }

    function limpiarErrores(formulario) {
        formulario.querySelectorAll('[data-error-for]').forEach(function (nodo) {
            nodo.textContent = '';
            nodo.classList.remove('is-success', 'is-pending');
        });
        formulario.querySelectorAll('input, select').forEach(function (campo) {
            campo.removeAttribute('aria-invalid');
            campo.classList.remove('input-error');
        });
    }

    function pintarErrores(formulario, detalles) {
        Object.keys(detalles).forEach(function (campo) {
            var nodo = formulario.querySelector('[data-error-for="' + campo + '"]');
            if (nodo) {
                nodo.textContent = detalles[campo];
                nodo.classList.remove('is-success', 'is-pending');
                var input = formulario.querySelector('#' + campo);
                if (input) {
                    input.setAttribute('aria-invalid', 'true');
                    input.classList.add('input-error');
                }
            }
        });
    }

    /* ---------------- formulario ---------------- */
    var formulario = document.getElementById('form-perfil');
    if (formulario) {
        var avisoPerfil = document.getElementById('aviso-perfil');
        var telefono = formulario.elements.telefono;
        var selectorPrefijo = formulario.elements.paisTelefono;
        var mensajeTelefono = formulario.querySelector('[data-error-for="telefono"]');
        var telefonoOriginal = telefono.value.trim();
        var regionOriginal = selectorPrefijo.value;
        var opcionOriginal = selectorPrefijo.selectedOptions[0];
        var prefijoOriginal = opcionOriginal ? opcionOriginal.dataset.prefijo : '';
        if (prefijoOriginal && telefonoOriginal.indexOf(prefijoOriginal) === 0) {
            telefono.value = telefonoOriginal.slice(prefijoOriginal.length);
        }
        var telefonoNacionalOriginal = telefono.value;
        var reglasTelefono = {
            AR: { longitudes: [10, 11, 12, 13] }, BO: { longitudes: [8] },
            BR: { longitudes: [10, 11] }, CA: { longitudes: [10] },
            CL: { longitudes: [9] }, CO: { longitudes: [10] },
            CR: { longitudes: [8] }, CU: { longitudes: [8] },
            DO: { longitudes: [10] }, EC: { longitudes: [8, 9] },
            ES: { longitudes: [9] }, GT: { longitudes: [8] },
            HN: { longitudes: [8] }, MX: { longitudes: [10] },
            NI: { longitudes: [8] }, PA: { longitudes: [8] },
            PE: { longitudes: [9], iniciaCon: '9' }, PY: { longitudes: [9] },
            SV: { longitudes: [8] }, US: { longitudes: [10] },
            UY: { longitudes: [8] }, VE: { longitudes: [10] }
        };
        var tiempoDisponibilidad;
        var disponibilidadTelefono = { valor: '', region: '', resultado: null, promesa: null };

        function obtenerNombrePais(opcion) {
            return opcion.textContent.replace(/^\+\d+\s*/, '').trim();
        }

        function listarDigitos(longitudes) {
            if (longitudes.length === 1) return String(longitudes[0]);
            if (longitudes.length === 2) return longitudes[0] + ' o ' + longitudes[1];
            return longitudes.slice(0, -1).join(', ') + ' o ' + longitudes[longitudes.length - 1];
        }

        function analizarTelefono() {
            var opcion = selectorPrefijo.selectedOptions[0];
            var region = selectorPrefijo.value;
            var prefijo = opcion.dataset.prefijo;
            var codigo = prefijo.replace(/^\+/, '');
            var regla = reglasTelefono[region];
            var bruto = telefono.value.trim();
            var compacto = bruto.replace(/\s/g, '');
            var digitos = bruto.replace(/\D/g, '');
            var empezoConMas = bruto.startsWith('+');
            var nacional = digitos;

            if (compacto && !/^\+?\d*$/.test(compacto)) {
                return { valido: false, incompleto: false,
                    motivo: 'El teléfono solo debe contener números; no se permiten letras ni símbolos.' };
            }
            if (!nacional) {
                return { valido: false, incompleto: true, motivo: 'El teléfono es obligatorio.' };
            }
            if (empezoConMas) {
                if (!digitos.startsWith(codigo)) {
                    return { valido: false, incompleto: false,
                        motivo: 'El número no corresponde al prefijo de ' + obtenerNombrePais(opcion) + '.' };
                }
                nacional = digitos.slice(codigo.length);
            } else if (regla && digitos.startsWith(codigo) && digitos.length > codigo.length
                    && regla.longitudes.includes(digitos.length - codigo.length)) {
                nacional = digitos.slice(codigo.length);
            }

            if (regla && nacional.startsWith('0')
                    && regla.longitudes.includes(nacional.length - 1)) {
                nacional = nacional.slice(1);
            }

            var e164 = prefijo + nacional;
            if (!regla) {
                var validoInternacional = /^\+[1-9]\d{7,14}$/.test(e164);
                return { valido: validoInternacional, incompleto: false, e164: e164,
                    region: region, motivo: 'Ingresa un teléfono válido para el país seleccionado.' };
            }

            var nombrePais = obtenerNombrePais(opcion);
            var textoLongitud = 'debe tener ' + listarDigitos(regla.longitudes) + ' dígitos';
            var minima = Math.min.apply(null, regla.longitudes);
            if (nacional.length < minima) {
                return { valido: false, incompleto: true, e164: e164, region: region,
                    motivo: 'El teléfono de ' + nombrePais + ' ' + textoLongitud + '.' };
            }
            if (!regla.longitudes.includes(nacional.length)) {
                return { valido: false, incompleto: false, e164: e164, region: region,
                    motivo: 'El teléfono de ' + nombrePais + ' ' + textoLongitud + '.' };
            }
            if (regla.iniciaCon && !nacional.startsWith(regla.iniciaCon)) {
                return { valido: false, incompleto: false, e164: e164, region: region,
                    motivo: 'El teléfono de ' + nombrePais + ' ' + textoLongitud
                        + ' y debe empezar con ' + regla.iniciaCon + '.' };
            }
            return { valido: true, incompleto: false, e164: e164, region: region, motivo: '' };
        }

        function estadoTelefono(tipo, texto) {
            var error = tipo === 'error';
            telefono.classList.toggle('input-error', error);
            selectorPrefijo.classList.toggle('input-error', error);
            telefono.setAttribute('aria-invalid', error ? 'true' : 'false');
            selectorPrefijo.setAttribute('aria-invalid', error ? 'true' : 'false');
            if (mensajeTelefono) {
                mensajeTelefono.textContent = texto || '';
                mensajeTelefono.classList.toggle('is-success', tipo === 'success');
                mensajeTelefono.classList.toggle('is-pending', tipo === 'pending');
            }
        }

        function validarTelefono(mostrarError) {
            var resultado = analizarTelefono();
            if (resultado.valido) {
                estadoTelefono('', '');
                return true;
            }
            if (resultado.incompleto && mostrarError !== true) {
                estadoTelefono('', '');
                return false;
            }
            estadoTelefono('error', resultado.motivo);
            return false;
        }

        function actualizarLongitudTelefono() {
            var regla = reglasTelefono[selectorPrefijo.value];
            telefono.maxLength = regla ? Math.max.apply(null, regla.longitudes) + 8 : 16;
        }

        function telefonoActual() {
            return selectorPrefijo.value === regionOriginal
                && telefono.value === telefonoNacionalOriginal;
        }

        function comprobarDisponibilidadTelefono() {
            var analisis = analizarTelefono();
            if (!analisis.valido) {
                validarTelefono(true);
                return Promise.resolve(false);
            }
            if (analisis.e164 === telefonoOriginal || telefonoActual()) {
                estadoTelefono('success', 'Este es tu teléfono actual.');
                return Promise.resolve(true);
            }
            if (disponibilidadTelefono.valor === analisis.e164
                    && disponibilidadTelefono.region === analisis.region) {
                if (disponibilidadTelefono.promesa) return disponibilidadTelefono.promesa;
                if (disponibilidadTelefono.resultado !== null) {
                    estadoTelefono(disponibilidadTelefono.resultado ? 'success' : 'error',
                        disponibilidadTelefono.resultado ? 'Teléfono disponible.' : 'Ya registrado');
                    return Promise.resolve(disponibilidadTelefono.resultado);
                }
            }

            var consulta = { valor: analisis.e164, region: analisis.region, resultado: null, promesa: null };
            disponibilidadTelefono = consulta;
            estadoTelefono('pendiente', 'Verificando la disponibilidad del teléfono…');
            var parametros = new URLSearchParams({
                campo: 'telefono', valor: analisis.e164, paisTelefono: analisis.region
            });
            consulta.promesa = json(BASE + '/disponibilidad?' + parametros.toString(), {
                method: 'GET', cache: 'no-store'
            }).then(function (respuesta) {
                if (disponibilidadTelefono !== consulta) return false;
                consulta.resultado = !!respuesta.disponible;
                consulta.promesa = null;
                estadoTelefono(consulta.resultado ? 'success' : 'error', respuesta.mensaje || 'Ya registrado');
                return consulta.resultado;
            }).catch(function (error) {
                if (disponibilidadTelefono === consulta) {
                    consulta.resultado = false;
                    consulta.promesa = null;
                    estadoTelefono('error', error.message || 'No se pudo comprobar el teléfono.');
                }
                return false;
            });
            return consulta.promesa;
        }

        function programarDisponibilidadTelefono() {
            clearTimeout(tiempoDisponibilidad);
            disponibilidadTelefono = { valor: '', region: '', resultado: null, promesa: null };
            if (!validarTelefono(false)) return;
            var analisis = analizarTelefono();
            if (analisis.e164 === telefonoOriginal || telefonoActual()) {
                estadoTelefono('success', 'Este es tu teléfono actual.');
                return;
            }
            estadoTelefono('pendiente', 'Verificando la disponibilidad del teléfono…');
            tiempoDisponibilidad = setTimeout(function () {
                comprobarDisponibilidadTelefono();
            }, 500);
        }

        actualizarLongitudTelefono();
        telefono.addEventListener('input', programarDisponibilidadTelefono);
        telefono.addEventListener('blur', function () {
            if (validarTelefono(true)) comprobarDisponibilidadTelefono();
        });
        selectorPrefijo.addEventListener('change', function () {
            actualizarLongitudTelefono();
            programarDisponibilidadTelefono();
        });

        formulario.addEventListener('submit', async function (evento) {
            evento.preventDefault();
            clearTimeout(tiempoDisponibilidad);
            limpiarErrores(formulario);
            aviso(avisoPerfil, '', false);

            if (!validarTelefono(true)) return;
            var analisisTelefono = analizarTelefono();
            var datos = {
                nombre: formulario.nombre.value.trim(),
                apellido: formulario.apellido.value.trim(),
                telefono: analisisTelefono.e164,
                paisTelefono: selectorPrefijo.value,
                edad: Number(formulario.edad.value)
            };

            var boton = formulario.querySelector('button[type="submit"]');
            boton.disabled = true;
            try {
                if (!await comprobarDisponibilidadTelefono()) {
                    aviso(avisoPerfil, 'Revisa el teléfono antes de guardar.', true);
                    return;
                }
                var perfil = await json(BASE + '/perfil', {
                    method: 'PUT',
                    headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': token() },
                    body: JSON.stringify(datos)
                });
                aviso(avisoPerfil, 'Datos guardados correctamente.', false);
                document.querySelectorAll('.perfil-hero__name').forEach(function (nodo) {
                    nodo.textContent = perfil.nombreCompleto;
                });
                document.querySelectorAll('.perfil-card--identidad h2').forEach(function (nodo) {
                    nodo.textContent = perfil.nombreCompleto;
                });
                document.querySelectorAll('.perfil-avatar').forEach(function (nodo) {
                    nodo.textContent = (perfil.nombre || '?').charAt(0).toUpperCase();
                });
                var telefonoRegistrado = document.getElementById('telefono-registrado');
                if (telefonoRegistrado) telefonoRegistrado.textContent = perfil.telefono;
                telefonoOriginal = perfil.telefono;
                regionOriginal = selectorPrefijo.value;
                telefonoNacionalOriginal = telefono.value;
                disponibilidadTelefono = { valor: '', region: '', resultado: null, promesa: null };
            } catch (error) {
                if (error.detalles && Object.keys(error.detalles).length) {
                    pintarErrores(formulario, error.detalles);
                    aviso(avisoPerfil, 'Revisa los campos marcados.', true);
                } else {
                    if (/teléfono/i.test(error.message || '')) estadoTelefono('error', error.message);
                    aviso(avisoPerfil, error.message, true);
                }
            } finally {
                boton.disabled = false;
            }
        });
    }

    /* ---------------- eliminar cuenta ---------------- */
    var confirmacion = document.getElementById('confirmacion');
    var btnEliminar = document.getElementById('btn-eliminar');
    if (confirmacion && btnEliminar) {
        confirmacion.addEventListener('input', function () {
            btnEliminar.disabled = confirmacion.value.trim().toUpperCase() !== 'ELIMINAR';
        });

        btnEliminar.addEventListener('click', function () {
            var avisoEliminar = document.getElementById('aviso-eliminar');
            if (!window.confirm('¿Seguro que deseas eliminar tu cuenta? Esta acción no se puede deshacer.')) {
                return;
            }
            btnEliminar.disabled = true;
            aviso(avisoEliminar, '', false);

            json(BASE + '/cuenta', { method: 'DELETE' })
                .then(function (respuesta) {
                    window.location.href = '/?cuenta=eliminada&mensaje='
                        + encodeURIComponent(respuesta.mensaje || 'Cuenta eliminada');
                })
                .catch(function (error) {
                    aviso(avisoEliminar, error.message, true);
                    btnEliminar.disabled = confirmacion.value.trim().toUpperCase() !== 'ELIMINAR';
                });
        });
    }

    /* ---------------- boleta ---------------- */
    var overlay = document.getElementById('boleta-overlay');
    var datosBoleta = document.getElementById('boleta-datos');
    var totalesBoleta = document.getElementById('boleta-totales');

    function cerrarBoleta() {
        if (overlay) overlay.hidden = true;
    }

    function dinero(valor) {
        return 'S/. ' + Number(valor || 0).toFixed(2);
    }

    function fila(contenido, esTotal) {
        return '<tr' + (esTotal ? ' class="is-total"' : '') + '><td colspan="2">' + contenido + '</td></tr>';
    }

    function par(etiqueta, valor) {
        return '<dt>' + etiqueta + '</dt><dd>' + (valor == null || valor === '' ? '—' : valor) + '</dd>';
    }

    function cargarBoleta(id) {
        json(BASE + '/reservas/' + id + '/boleta').then(function (boleta) {
            datosBoleta.innerHTML =
                par('N° boleta', boleta.numeroBoleta) +
                par('Cliente', boleta.cliente) +
                par('Documento', boleta.tipoDocumento + ' ' + boleta.numDocumento) +
                par('Correo', boleta.correoElectronico) +
                par('Suite', boleta.suite) +
                par('Habitación', boleta.habitacion) +
                par('Turno', boleta.modalidad) +
                par('Ingreso', boleta.fechaInicio) +
                par('Salida', boleta.fechaFin) +
                par('Estado', boleta.estado) +
                par('Método de pago', boleta.metodoPago) +
                par('Personas', boleta.cantidadPersonas) +
                par('Emisión', boleta.fechaEmision);

            totalesBoleta.innerHTML =
                '<tr><td>Subtotal</td><td>' + dinero(boleta.subtotal) + '</td></tr>' +
                '<tr><td>IGV (18%)</td><td>' + dinero(boleta.igv) + '</td></tr>' +
                '<tr><td>Valor total</td><td>' + dinero(boleta.total) + '</td></tr>';

            overlay.hidden = false;
        }).catch(function (error) {
            window.alert(error.message);
        });
    }

    document.addEventListener('click', function (evento) {
        var boton = evento.target.closest('[data-boleta]');
        if (boton) {
            cargarBoleta(boton.getAttribute('data-boleta'));
        }
    });

    var btnCerrar = document.getElementById('boleta-cerrar');
    var btnVolver = document.getElementById('boleta-volver');
    if (btnCerrar) btnCerrar.addEventListener('click', cerrarBoleta);
    if (btnVolver) btnVolver.addEventListener('click', cerrarBoleta);
    if (overlay) {
        overlay.addEventListener('click', function (evento) {
            if (evento.target === overlay) cerrarBoleta();
        });
    }
    document.addEventListener('keydown', function (evento) {
        if (evento.key === 'Escape' && overlay && !overlay.hidden) cerrarBoleta();
    });
})();
