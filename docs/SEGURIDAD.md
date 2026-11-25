# Seguridad

## Login y sesión (RNF-S01, RNF-S03, RNF-S05)

- Las contraseñas se guardan con **bcrypt** (costo 10) en `usuarios.password_hash`. La BD rechaza cualquier valor que no sea un hash bcrypt.
- El login compara con `BCryptPasswordEncoder.matches()` de Spring Security. Si el correo no existe o la contraseña está mal, se devuelve **el mismo mensaje**, para no revelar qué correos existen.
- El token JWT lleva: `id_usuario`, `id_empresa_soporte`, `rol` y la lista de `permisos`. Vence a los **30 minutos**. Un cliente de la API lo renueva con `GET /auth/yo` mientras el usuario está activo. Las páginas web usan una sesión que se cierra tras 30 minutos sin actividad.
- Las contraseñas nuevas deben tener **mínimo 8 caracteres con mayúscula, minúscula, número y símbolo**, no pueden ser de diccionario (`password`, `qwerty`…) ni contener el usuario del correo (`PoliticaPassword`). Se valida en la pantalla de usuarios **y** en `UsuarioService`, así que la API tampoco acepta una débil (`422 PASSWORD_DEBIL`).
- Todo el tráfico va por **HTTPS** (RNF-S04). En el servidor publicado lo pone la plataforma; en local, con el perfil `https` (ver abajo).

## HTTPS en local (perfil `https`)

```powershell
powershell -ExecutionPolicy Bypass -File scripts\crear-certificado-local.ps1   # una sola vez
$env:SPRING_PROFILES_ACTIVE="https"; .\mvnw spring-boot:run                    # https://localhost:8443
```

- El script crea `certificados/hols-local.p12` (certificado propio para `localhost`, no se sube a Git) y pone su clave en `.env` como `SSL_KEYSTORE_PASSWORD`. El navegador avisa que el certificado es propio: es normal en local.
- Solo TLS 1.3 y 1.2. La cookie de sesión sale con `Secure`, además de `HttpOnly` y `SameSite=Lax`.
- Por HTTPS el sistema envía **HSTS** (`max-age=31536000; includeSubDomains`): el navegador ya no acepta abrirlo por HTTP durante un año.
- Cabeceras en todas las páginas: CSP, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin` y `Permissions-Policy` (cámara solo para Escanear QR; sin micrófono ni ubicación). Lo prueba `CabecerasHttpsTest`.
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

**Opcional (Row Level Security):** la sección 6 del script 01 trae políticas listas para activar. Para usarlas, el backend debe conectarse con un rol que no sea dueño de las tablas y hacer `set_config('app.id_empresa_soporte', <id>, true)` en cada transacción.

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

- En Render gratis no hay respaldo automático: antes de cada despliegue importante se saca un `pg_dump` manual con la External Database URL (con el plan pagado Render guarda respaldos diarios).
- Objetivo de recuperación: menos de 4 horas (RTO).

## Escaneo con OWASP ZAP (17/11/2026)

ZAP 2.16.1 contra `https://localhost:9443`, solo en local, con la sesión de `auditor@hols.test` (rol de solo lectura, para que el escaneo activo no cree ni borre datos). Plan: [`seguridad/zap-plan.yaml`](../seguridad/zap-plan.yaml). Recorrió 195 URLs: spider, escaneo pasivo y activo (inyección SQL, XSS, path traversal, cabeceras…).

| Alerta | Riesgo | Corrección |
|---|---|---|
| Buffer Overflow en `/auditoria` (`desde`, `hasta`, `usuario`) | Media | Un filtro con un valor imposible daba **500**. Ahora `WebExceptionHandler` responde **400 "Filtro no válido"**. |
| CSP: `style-src 'unsafe-inline'` | Media | Las barras de los gráficos usaban `style="width:…"`. Ahora llevan `data-ancho` y `app.js` pone el ancho; la CSP ya no permite estilos en línea. |

Segundo escaneo: **0 altas, 0 medias, 0 bajas**. Quedan 3 informativas que no son fallas: la palabra "select" en un comentario de `app.js`, los valores del filtro que se vuelven a mostrar en el formulario (escapados por Thymeleaf; el escaneo activo de XSS no encontró nada) y el *User Agent Fuzzer* (solo informa que probó varios navegadores).

## Revisión del código con SonarQube (SAST, 18/11/2026)

SonarQube Community Build 26.11 en local (`http://localhost:9000`), con un token de tipo *Global Analysis Token* que no se guarda en el proyecto. Se analiza con [`scripts/analizar-sonarqube.ps1`](../scripts/analizar-sonarqube.ps1), que pide el token, corre `mvnw verify` (pruebas y cobertura de JaCoCo) y sube el resultado.

| Hallazgo | Severidad | Corrección |
|---|---|---|
| `java:S6437` "contraseña comprometida" en `AuthService` | Blocker | El hash de relleno del login (para que un correo inexistente tarde lo mismo) salía de un texto fijo. Ahora sale de un `UUID` al azar. |
| `java:S4502` CSRF desactivado | High | Revisado: solo aplica a `/api/**`, que es *stateless* y usa JWT en la cabecera, sin cookies. Las páginas web sí tienen CSRF (`SeguridadWebLoginTest`). Justificado en `SecurityConfig` con `NOSONAR`. |
| `java:S8786` regex del correo con backtracking (ReDoS) | Medium | `Textos.EMAIL_BD` usa cuantificadores posesivos y partes del dominio sin punto: tiempo lineal. Prueba con un texto de 50 000 caracteres. |
| `java:S6218` records con `byte[]` (4) | Medium | `ActaPdf`, `ArchivoEntrante`, `ArchivoDescarga` y `DatosActa` comparan el contenido del arreglo y su `toString` no imprime los bytes (`RegistrosConBytesTest`). |

Resultado: **0 issues**, nota **A** en seguridad, confiabilidad y mantenibilidad, y *quality gate* aprobado (código nuevo con 97.7% de cobertura). Evidencias en `presentacion/evidencias_seguridad/sonarqube/`.

## Clave JWT obligatoria (A02)

`app.jwt.secret` ya no tiene valor por defecto. Si falta `JWT_SECRET`, tiene menos de 32 caracteres o es la clave de ejemplo que estuvo en el repositorio, el sistema no arranca (`JwtServiceTest`). Las pruebas usan su propia clave en `src/test/resources/config/application.properties`.

## Prueba manual con Burp Suite (pentest, 18/11/2026)

Burp Suite Community 2026.3.3 contra `https://localhost:9443`, solo en local, con correos de prueba que no son de nadie (`demo.ataque@hols.test`).

1. **Repeater:** `POST /api/v1/auth/login` armado a mano con una contraseña incorrecta → `401 CREDENCIALES_INVALIDAS`.
2. **Intruder (Sniper):** la misma petición con 6 contraseñas seguidas. La petición original y los 4 primeros intentos → **401**; desde el 6.º intento → **429 `CUENTA_BLOQUEADA`** con `minutos_restantes: 15`.

Corresponde a la fila de la matriz de la sesión 27: *Login · A07 Fallas de autenticación · Fuerza bruta · Burp Intruder · bloquea tras 5 intentos fallidos* → **Pasa**. Evidencias en `presentacion/evidencias_seguridad/burp/`.
