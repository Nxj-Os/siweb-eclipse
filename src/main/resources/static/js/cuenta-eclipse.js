(() => {
    'use strict';

    const boton = document.querySelector('.sidebar-account-trigger');
    const dialogo = document.getElementById('account-help-dialog');
    if (!boton || !dialogo) return;

    boton.addEventListener('click', () => {
        dialogo.showModal();
        boton.setAttribute('aria-expanded', 'true');
    });
    dialogo.querySelector('.account-help-dialog__close')
        ?.addEventListener('click', () => dialogo.close());
    dialogo.addEventListener('click', (evento) => {
        if (evento.target === dialogo) dialogo.close();
    });
    dialogo.addEventListener('close', () => {
        boton.setAttribute('aria-expanded', 'false');
        boton.focus();
    });
})();