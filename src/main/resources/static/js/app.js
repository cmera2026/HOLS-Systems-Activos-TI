// Comportamiento común de las páginas. Va en un archivo aparte porque la
// política CSP no permite scripts en línea (onclick, <script> dentro del HTML).
(function () {
    "use strict";

    // Barras de los gráficos: el ancho llega en data-ancho y se aplica aquí, porque la
    // CSP tampoco permite estilos en línea (style="..."). Asignar .style desde JS sí se permite.
    document.querySelectorAll("[data-ancho]").forEach(function (barra) {
        var ancho = Number(barra.getAttribute("data-ancho"));
        if (isFinite(ancho)) { barra.style.width = Math.max(0, Math.min(100, ancho)) + "%"; }
    });

    // PWA: registra el service worker (solo funciona en HTTPS o en localhost)
    if ("serviceWorker" in navigator) {
        window.addEventListener("load", function () {
            navigator.serviceWorker.register("/sw.js").catch(function () { /* sin PWA, la web sigue igual */ });
        });
    }

    // Botón "Instalar app": el navegador avisa cuando la PWA se puede instalar
    var instalacion = null;
    window.addEventListener("beforeinstallprompt", function (evento) {
        evento.preventDefault();
        instalacion = evento;
        document.querySelectorAll("[data-instalar-app]").forEach(function (b) { b.hidden = false; });
    });
    document.querySelectorAll("[data-instalar-app]").forEach(function (boton) {
        boton.addEventListener("click", function () {
            if (!instalacion) { return; }
            instalacion.prompt();
            instalacion.userChoice.finally(function () {
                instalacion = null;
                boton.hidden = true;
            });
        });
    });
    window.addEventListener("appinstalled", function () {
        document.querySelectorAll("[data-instalar-app]").forEach(function (b) { b.hidden = true; });
    });

    // Menú lateral en celulares
    document.querySelectorAll("[data-abrir-menu]").forEach(function (boton) {
        boton.addEventListener("click", function () {
            var app = document.querySelector(".app");
            var abierto = app.classList.toggle("menu-abierto");
            boton.setAttribute("aria-expanded", String(abierto));
        });
    });

    // Los filtros (select) se aplican apenas cambian, sin buscar el botón
    document.querySelectorAll("[data-autoenviar]").forEach(function (control) {
        control.addEventListener("change", function () {
            control.form.submit();
        });
    });

    // Pestañas de la ficha (Historial / Documentos). Si la URL trae #documentos se abre esa
    var pestanas = document.querySelectorAll("[role=tab]");
    function mostrar(pestana) {
        pestanas.forEach(function (otra) {
            var activa = otra === pestana;
            otra.setAttribute("aria-selected", String(activa));
            document.getElementById(otra.getAttribute("aria-controls")).hidden = !activa;
        });
    }
    pestanas.forEach(function (pestana) {
        pestana.addEventListener("click", function () { mostrar(pestana); });
        if (location.hash === "#" + pestana.getAttribute("aria-controls")) { mostrar(pestana); }
    });

    // Registrar equipo: al elegir el tipo solo quedan sus modelos, y la serie
    // se marca obligatoria u opcional según el modelo (requiere_serie)
    var selectorTipo = document.querySelector("[data-filtra-modelos]");
    var selectorModelo = document.getElementById("idModelo");
    var marcaSerie = document.getElementById("serie-obligatoria");
    function filtrarModelos() {
        var tipo = selectorTipo.value;
        Array.prototype.forEach.call(selectorModelo.options, function (opcion) {
            if (!opcion.value) { return; }
            var visible = !tipo || opcion.dataset.tipo === tipo;
            opcion.hidden = !visible;
            if (!visible && opcion.selected) { selectorModelo.value = ""; }
        });
        actualizarSerie();
    }
    function actualizarSerie() {
        var opcion = selectorModelo.options[selectorModelo.selectedIndex];
        marcaSerie.textContent = opcion && opcion.dataset.requiereSerie === "false" ? "(opcional)" : "*";
    }
    if (selectorTipo && selectorModelo && marcaSerie) {
        selectorTipo.addEventListener("change", filtrarModelos);
        selectorModelo.addEventListener("change", actualizarSerie);
        filtrarModelos();
    }

    // Nueva asignación: solo se ofrecen los colaboradores del cliente elegido
    var selectorCliente = document.querySelector("[data-filtra-colaboradores]");
    var selectorColaborador = document.getElementById("idColaborador");
    function filtrarColaboradores() {
        var cliente = selectorCliente.value;
        Array.prototype.forEach.call(selectorColaborador.options, function (opcion) {
            if (!opcion.value) { return; }
            var visible = cliente !== "" && opcion.dataset.cliente === cliente;
            opcion.hidden = !visible;
            if (!visible && opcion.selected) { selectorColaborador.value = ""; }
        });
    }
    if (selectorCliente && selectorColaborador) {
        selectorCliente.addEventListener("change", filtrarColaboradores);
        filtrarColaboradores();
    }

    // Las notificaciones se ocultan solas a los 5 segundos
    document.querySelectorAll(".toast").forEach(function (toast) {
        setTimeout(function () {
            toast.style.opacity = "0";
            setTimeout(function () { toast.remove(); }, 300);
        }, 5000);
    });
})();
