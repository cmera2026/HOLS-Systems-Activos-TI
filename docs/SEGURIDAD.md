# Seguridad

## Login y sesión (RNF-S01, RNF-S03, RNF-S05)

- Las contraseñas se guardan con **bcrypt** (costo 10) en `usuarios.password_hash`. La BD rechaza cualquier valor que no sea un hash bcrypt.
- El login compara con `BCryptPasswordEncoder.matches()` de Spring Security. Si el correo no existe o la contraseña está mal, se devuelve **el mismo mensaje**, para no revelar qué correos existen.
- El token JWT lleva: `id_usuario`, `id_empresa_soporte`, `rol` y la lista de `permisos`. Vence a los **30 minutos**. Un cliente de la API lo renueva con `GET /auth/yo` mientras el usuario está activo. Las páginas web usan una sesión que se cierra tras 30 minutos sin actividad.
- Todo el tráfico va por **HTTPS** (Railway lo da por defecto) (RNF-S04).
- El token se guarda en memoria o en `sessionStorage`, no en `localStorage`.

## Roles y permisos (RRN-09, RNF-S02)

La tabla `rol_permiso` define qué puede hacer cada rol. Spring Security (`@PreAuthorize` en cada endpoint) revisa que el permiso esté en el token; si no está, responde `403`.

| Permiso | Admin | Coordinador | Gerente | Técnico | Auditor |
|---|:-:|:-:|:-:|:-:|:-:|
| EQUIPO_VER | ✓ | ✓ | ✓ | ✓ | |
| EQUIPO_CREAR / EQUIPO_EDITAR / QR_GENERAR | | ✓ | | | |
| DOC_SUBIR | | ✓ | | ✓ | |
| DOC_VER | | ✓ | ✓ | ✓ | |
| ASIG_CREAR / ACTA_GENERAR | | ✓ | | | |
| ASIG_DEVOLVER | | | | ✓ | |
| EQUIPO_ESTADO | | ✓ | | ✓ | |
| HISTORIAL_VER | | ✓ | ✓ | ✓ | |
| REPORTE_VER | | ✓ | ✓ | | |
| CLIENTE_GESTIONAR | ✓ | ✓ | | | |
| USUARIO_GESTIONAR / PERMISO_GESTIONAR | ✓ | | | | |
| AUDITORIA_VER | | | | | ✓ |

Si un administrador cambia los permisos de un rol, el cambio se aplica cuando el usuario vuelve a iniciar sesión o renueva el token.

Las páginas también ocultan los botones y opciones del menú que el usuario no puede usar (`sec:authorize`), pero **eso es solo comodidad: la seguridad real está en los controladores** (`@PreAuthorize`).

Lo que es exclusivo de un rol y no de un permiso (el cobro mensual estimado, solo Administrador) se controla con la autoridad `ROL_ADMINISTRADOR`.

## Aislamiento entre empresas (multi-tenant, RNF-S06)

Hay tres capas, de afuera hacia adentro:

1. **API:** toda consulta filtra por el `id_empresa_soporte` del token. Si un recurso es de otra empresa, se responde `404` (no `403`), para no confirmar que existe.
2. **BD, llaves foráneas compuestas:** el cliente propietario de un equipo, el colaborador de una asignación y la asignación de un documento tienen que coincidir con su tenant o equipo, o la BD rechaza el INSERT.
3. **BD, triggers:** al asignar se valida que cliente, técnico y coordinador sean de la misma empresa que el equipo.

**Opcional (Row Level Security):** la sección 6 del script 01 trae políticas listas para Supabase. Para usarlas, el backend debe conectarse con un rol que no sea dueño de las tablas y hacer `set_config('app.id_empresa_soporte', <id>, true)` en cada transacción.

## Páginas web (Vista Thymeleaf)

- Login con formulario y sesión; **CSRF activo** en todos los formularios (Thymeleaf agrega el token con `th:action`).
- Toda la salida se escapa con `th:text` (nunca `th:utext`).
- Cabecera **Content-Security-Policy**: los scripts solo pueden venir del propio servidor; no hay JavaScript en línea.
- `@InitBinder` limita los campos que se aceptan de cada formulario (evita *mass assignment*).
- Los archivos subidos se validan por su contenido real (PDF, JPG, PNG) y no por la extensión.

## Usuario de base de datos con mínimo privilegio

La aplicación se conecta como `hols_app` (`database/HS_BD_03_usuario_app.sql`):

- `SELECT` en todas las tablas y vistas.
- `INSERT, UPDATE` solo en `empresas_cliente`, `colaboradores`, `usuarios`, `equipos`, `asignaciones` y `documentos`.
- `INSERT` en `movimientos` y `auditoria` (los triggers escriben ahí).
- `INSERT, DELETE` solo en `rol_permiso` (la matriz de permisos se reemplaza).
- Sin `DELETE` en el resto, sin `CREATE`, sin `DROP`, sin acceso de superusuario.

## Consultas SQL

- Siempre consultas **parametrizadas**. Nunca armar SQL concatenando texto del usuario.
- Los filtros de orden (`ORDER BY`) se eligen de una lista cerrada en el backend, nunca se toma el nombre de la columna del request.

## Documentos (RNF-S07)

- El bucket `documentos` es **privado**. Los archivos se descargan con una URL firmada que vence en 5 minutos, y solo después de validar el permiso y el tenant.
- Se aceptan solo PDF, JPG y PNG de hasta 10 MB (la API lo valida y la BD tiene un CHECK de respaldo).
- La ruta en Storage empieza con `tenant-{id}`, así que un archivo nunca se mezcla entre empresas.

## Código QR

- El QR contiene `QR_BASE_URL + codigo_qr` (un UUID aleatorio), no el `id_equipo`. Nadie puede cambiar un número en la URL y ver otro equipo.
- Al abrir el enlace se pide iniciar sesión, y solo se muestra la ficha si el equipo es de la empresa del usuario.

## Auditoría (RI-09, RRN-10)

- Cada INSERT, UPDATE y DELETE en `equipos`, `asignaciones`, `documentos`, `usuarios`, `empresas_cliente` y `colaboradores` queda en `auditoria` con el usuario, la fecha, la IP y los datos antes y después.
- El backend debe hacer `set_config('app.id_usuario', …)` y `set_config('app.ip', …)` al inicio de cada transacción que escribe.
- `password_hash` nunca se guarda en la auditoría.
- Nadie puede modificar ni borrar la auditoría ni el historial. La BD lo bloquea con un trigger.

## Respaldo (RNF-F02, RNF-F03)

- Supabase hace un respaldo diario automático. Antes de cada despliegue importante, además, se saca un `pg_dump` manual.
- Objetivo de recuperación: menos de 4 horas (RTO).
