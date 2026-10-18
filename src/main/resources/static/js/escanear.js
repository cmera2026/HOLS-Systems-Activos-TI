// Lectura del QR con la cámara usando BarcodeDetector (Chrome en Android).
// Si el navegador no lo soporta se avisa y queda la búsqueda manual.
(function () {
    "use strict";

    var visor = document.querySelector("[data-escaner]");
    if (!visor) { return; }

    var video = visor.querySelector("video");
    var boton = visor.querySelector("[data-iniciar-camara]");
    var estado = visor.querySelector("[data-estado-escaner]");
    var rutaQr = visor.dataset.rutaQr;
    var rutaBuscar = visor.dataset.rutaBuscar;
    var UUID = /([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})/i;

    function avisar(texto) { estado.textContent = texto; }

    if (!("BarcodeDetector" in window) || !navigator.mediaDevices) {
        boton.hidden = true;
        avisar("Este navegador no puede leer QR desde la página. Usa la cámara del celular o escribe el código.");
        return;
    }

    // Lo que trae la etiqueta es una URL .../q/{uuid}: se abre esa ruta en este mismo
    // sistema (nunca se navega a la URL leída, que podría ser de otro sitio)
    function abrir(texto) {
        var uuid = UUID.exec(texto);
        location.href = uuid ? rutaQr + uuid[1] : rutaBuscar + "?codigo=" + encodeURIComponent(texto.trim());
    }

    boton.addEventListener("click", function () {
        var detector = new BarcodeDetector({ formats: ["qr_code"] });
        navigator.mediaDevices.getUserMedia({ video: { facingMode: "environment" }, audio: false })
            .then(function (flujo) {
                video.srcObject = flujo;
                video.hidden = false;
                boton.hidden = true;
                avisar("Buscando el código QR…");
                return video.play().then(function () { leer(detector, flujo); });
            })
            .catch(function () {
                avisar("No se pudo usar la cámara. Revisa el permiso del navegador o escribe el código.");
            });
    });

    function leer(detector, flujo) {
        detector.detect(video)
            .then(function (codigos) {
                if (codigos.length > 0) {
                    avisar("Código leído, abriendo la ficha…");
                    flujo.getTracks().forEach(function (pista) { pista.stop(); });
                    abrir(codigos[0].rawValue);
                } else {
                    requestAnimationFrame(function () { leer(detector, flujo); });
                }
            })
            .catch(function () { requestAnimationFrame(function () { leer(detector, flujo); }); });
    }
})();
