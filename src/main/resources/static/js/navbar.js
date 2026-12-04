(function () {
    "use strict";

    var boton = document.querySelector(".site-navbar__toggle");
    var menu = document.getElementById("site-navbar-menu");
    if (!boton || !menu) {
        return;
    }

    function alternar(abrir) {
        var abierto = typeof abrir === "boolean" ? abrir : !menu.classList.contains("is-open");
        menu.classList.toggle("is-open", abierto);
        boton.setAttribute("aria-expanded", abierto ? "true" : "false");
        boton.setAttribute("aria-label", abierto ? "Cerrar menú de navegación" : "Abrir menú de navegación");
    }

    function marcarActivo() {
        var ruta = window.location.pathname;
        var enlaces = menu.querySelectorAll("a.site-navbar__link[href]");
        Array.prototype.forEach.call(enlaces, function (enlace) {
            var href = enlace.getAttribute("href") || "";
            if (href.charAt(0) !== "/" || href === "/") {
                return;
            }
            if (ruta === href || ruta.indexOf(href + "/") === 0) {
                enlace.classList.add("site-navbar__link--active");
            }
        });
    }

    marcarActivo();

    boton.addEventListener("click", function () {
        alternar();
    });

    menu.addEventListener("click", function (evento) {
        if (evento.target instanceof Element && evento.target.closest("a")) {
            alternar(false);
        }
    });

    document.addEventListener("keydown", function (evento) {
        if (evento.key === "Escape" && menu.classList.contains("is-open")) {
            alternar(false);
            boton.focus();
        }
    });

    document.addEventListener("click", function (evento) {
        var navbar = document.querySelector(".site-navbar");
        if (navbar && !navbar.contains(evento.target) && menu.classList.contains("is-open")) {
            alternar(false);
        }
    });
})();
