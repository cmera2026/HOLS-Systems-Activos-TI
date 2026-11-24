// Service worker de la PWA: lo que permite instalar HOLS Activos en el celular.
// Solo guarda lo público (estilos, scripts, íconos y la página "sin conexión").
// Las páginas con datos de equipos y la API NUNCA se guardan en el celular:
// son de una empresa y pueden cambiar, así que siempre se piden al servidor.
"use strict";

var VERSION = "hols-v2"; // subirla al cambiar hols.css o los .js, para renovar lo guardado
var SIN_CONEXION = "/offline.html";
var ESTATICOS = [
    SIN_CONEXION,
    "/css/hols.css",
    "/js/app.js",
    "/js/escanear.js",
    "/favicon.svg",
    "/img/app/icono-192.png"
];

self.addEventListener("install", function (evento) {
    evento.waitUntil(caches.open(VERSION).then(function (cache) { return cache.addAll(ESTATICOS); }));
    self.skipWaiting();
});

// Borra lo guardado por versiones anteriores
self.addEventListener("activate", function (evento) {
    evento.waitUntil(caches.keys().then(function (nombres) {
        return Promise.all(nombres.filter(function (n) { return n !== VERSION; })
            .map(function (n) { return caches.delete(n); }));
    }).then(function () { return self.clients.claim(); }));
});

function esEstatico(url) {
    return /^\/(css|js|img)\//.test(url.pathname) || url.pathname === "/favicon.svg";
}

self.addEventListener("fetch", function (evento) {
    var peticion = evento.request;
    var url = new URL(peticion.url);
    if (peticion.method !== "GET" || url.origin !== self.location.origin) {
        return; // POST, formularios y otros sitios (Google Fonts): el navegador los maneja normal
    }

    // Páginas: siempre del servidor; si no hay red, la página "sin conexión"
    if (peticion.mode === "navigate") {
        evento.respondWith(fetch(peticion).catch(function () { return caches.match(SIN_CONEXION); }));
        return;
    }

    // Estilos, scripts e íconos: se muestran al instante desde el celular y se actualizan por detrás
    if (esEstatico(url)) {
        evento.respondWith(caches.open(VERSION).then(function (cache) {
            return cache.match(peticion).then(function (guardado) {
                var deRed = fetch(peticion).then(function (respuesta) {
                    if (respuesta.ok) { cache.put(peticion, respuesta.clone()); }
                    return respuesta;
                }).catch(function () { return guardado; });
                return guardado || deRed;
            });
        }));
    }
    // Todo lo demás (API /api/**, imágenes QR, PDF, Excel): directo al servidor, sin guardar
});
