# Pantallas del prototipo

El prototipo UX/UI tiene 12 pantallas y un componente reutilizable (el menú lateral). Las de escritorio miden 1440 × 900 y las del técnico son móviles de 390 × 844. Las pantallas están enlazadas entre sí: en modo Play se puede recorrer el flujo completo.

## Guía visual

| Elemento | Valor |
|---|---|
| Color principal (menú, botones) | `#0F4C5A` / `#0F5E6E` |
| Fondo | `#F3F5F4` · tarjetas `#FFFFFF` con borde `#DCE3E6` |
| Acento (QR, avatar) | `#F2B544` |
| Estado Disponible | fondo `#DDF1E4`, texto `#16623A` |
| Estado Asignado | fondo `#DCE8F7`, texto `#1D5FA8` |
| Estado En reparación | fondo `#FBEBCF`, texto `#8A5300` |
| Estado Descartado | fondo `#E6E9EB`, texto `#4F5B63` |
| Títulos | Sora 600 |
| Texto | IBM Plex Sans |
| Códigos y series | IBM Plex Mono |
| Botones y campos | alto mínimo 42–48 px, esquinas de 8 px |

Los estados **siempre** llevan texto además del color (accesibilidad).

## Pantallas

| # | Pantalla | Rol | CU | Endpoints | Permiso |
|---|---|---|---|---|---|
| 01 | Iniciar sesión | Todos | CU-15 | `POST /auth/login` | — |
| 02 | Panel principal | Coordinador, Gerente | CU-13 | `GET /reportes/disponibilidad`, `GET /equipos?orden=reciente`, `GET /asignaciones?activa=true` | EQUIPO_VER |
| 03 | Buscar equipos | Coordinador, Técnico, Gerente | CU-02, CU-13 | `GET /equipos`, `GET /catalogos/*`, `GET /clientes` | EQUIPO_VER |
| 04 | Ficha del equipo | Coordinador, Técnico, Gerente | CU-03, CU-06, CU-11 | `GET /equipos/:id`, `GET /equipos/:id/historial`, `GET /equipos/:id/documentos`, `POST /equipos/:id/documentos` | EQUIPO_VER, DOC_VER, HISTORIAL_VER |
| 05 | Registrar equipo | Coordinador | CU-01, CU-04 | `GET /catalogos/modelos`, `POST /equipos`, `GET /equipos/:id/qr.png` | EQUIPO_CREAR, QR_GENERAR |
| 06 | Nueva asignación | Coordinador | CU-07 | `GET /clientes`, `GET /clientes/:id/colaboradores`, `GET /usuarios?rol=TECNICO`, `POST /asignaciones` | ASIG_CREAR |
| 07 | Acta de entrega | Coordinador | CU-08 | `GET /asignaciones/:id/acta.pdf`, `POST /equipos/:id/documentos` | ACTA_GENERAR, DOC_SUBIR |
| 08 | Reportes | Gerente, Coordinador | CU-12, CU-14 | `GET /reportes/*?formato=` | REPORTE_VER |
| 09 | Usuarios y roles | Administrador | CU-16, CU-17 | `GET/POST/PATCH /usuarios`, `GET /roles`, `PUT /roles/:id/permisos` | USUARIO_GESTIONAR, PERMISO_GESTIONAR |
| 10 | Auditoría | Auditor interno | CU-18 | `GET /auditoria` | AUDITORIA_VER |
| 11 | Móvil · Escanear QR | Técnico | CU-02, RC-05 | `GET /equipos/qr/:codigo_qr` | EQUIPO_VER |
| 12 | Móvil · Registrar devolución | Técnico | CU-09, CU-05 | `PATCH /asignaciones/:id/devolucion`, `POST /equipos/:id/documentos` (foto) | ASIG_DEVOLVER, DOC_SUBIR |

## Comportamientos que el prototipo ya muestra

- **03 Buscar equipos:** los filtros de estado y la búsqueda funcionan en vivo; si no hay resultados, sale un mensaje con qué probar.
- **04 Ficha:** el botón *Asignar* aparece deshabilitado cuando el equipo ya está asignado, con el aviso de la regla RRN-05. Las pestañas Historial y Documentos funcionan.
- **05 Registrar equipo:** si escribes la serie `DL5440-0001` y guardas, aparece el error de serie duplicada; con otra serie se muestra el código `EQ-000011` y su QR.
- **06 Nueva asignación:** el panel derecho explica las 4 validaciones que hace la BD antes de guardar.
- **12 Devolución (móvil):** al elegir *Con falla* o *Irreparable* aparece el botón de foto de evidencia; al registrar, se muestra el estado final del equipo.

## Estados vacíos y errores

| Caso | Qué se muestra |
|---|---|
| Búsqueda sin resultados | "No hay equipos con esos filtros…" |
| Equipo sin documentos | Solo el botón de adjuntar, con los formatos permitidos |
| Equipo sin historial | "Todavía no hay movimientos" (en la práctica no pasa: el REGISTRO se crea solo) |
| Error de la API (`422` / `409`) | Mensaje en rojo debajo del campo o arriba del formulario, en español y con qué hacer |
| Sin conexión | "No se pudo conectar. Revisa tu internet e inténtalo otra vez." |
| Token vencido | Vuelve al login con "Tu sesión se cerró por inactividad." |
