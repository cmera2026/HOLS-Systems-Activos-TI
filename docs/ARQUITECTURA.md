# Arquitectura

> **Cambio respecto a la versión anterior:** el frontend ya no es un proyecto aparte en Vercel. Siguiendo
> el modelo MVC de la Sesión 17 (Semana 9), la **Vista se hace con Thymeleaf dentro de la misma aplicación
> Spring Boot**. La API REST con JWT se mantiene para la app móvil o cualquier otro cliente.

## Componentes

```mermaid
flowchart LR
    U1[Coordinador / Gerente / Admin / Auditor<br/>navegador de escritorio] -- HTTPS + sesión --> APP
    U2[Técnico de campo<br/>navegador del celular] -- HTTPS + sesión --> APP
    M[App móvil u otro cliente] -- HTTPS + JWT --> APP
    APP[Aplicación Spring Boot<br/>Vista Thymeleaf + API REST<br/>Render · Docker] -- SQL con parámetros<br/>usuario hols_app --> DB[(PostgreSQL 18<br/>Render)]
    APP -- guardar / leer --> ST[(Archivos<br/>carpeta local o Supabase Storage)]
```

- Una sola aplicación atiende las **páginas web** (`/`, `/equipos`, `/asignaciones`...) y la **API REST** (`/api/v1/**`).
- Las páginas y la API usan **los mismos servicios**: la lógica de negocio no está repetida.
- La aplicación se conecta a la BD con el usuario **`hols_app`**, que tiene el mínimo privilegio necesario
  (ver `database/HS_BD_03_usuario_app.sql`). Nunca con el superusuario.
- La **BD** se encarga de las reglas de negocio más críticas (triggers, FK compuestas, CHECK). Aunque la aplicación
  tenga un error, la BD no deja guardar datos inválidos.
- Los **archivos** (actas, facturas, fotos) se guardan detrás de la interfaz `ArchivoDAO`. Hoy en una carpeta local
  (`ArchivoDAOLocal`); para Supabase Storage se agrega otra implementación y se cambia `STORAGE_TIPO`. En la BD solo
  se guarda la ruta.

## Capas (MVC + DAO)

```
Vista               Controlador                    Servicio                     DAO                    BD
templates/*.html →  controller/web (@Controller) → service/ (reglas, @Transactional) → dao/ (Spring Data) → PostgreSQL
                    controller/api (@RestController, JSON)  ↗
```

| Capa | Paquete | Responsabilidad |
|---|---|---|
| Vista | `src/main/resources/templates`, `static` | Mostrar datos (Thymeleaf, `th:text` escapa la salida) |
| Controlador | `controller.web`, `controller.api` | Recibir la petición, validar (`@Valid`), revisar el permiso (`@PreAuthorize`), elegir la vista o el JSON |
| Servicio | `service` | Reglas de negocio, transacciones, aislamiento por empresa |
| DAO | `dao` | Acceso a datos: interfaces Spring Data JPA (el Repository cumple el rol del DAO) y `ArchivoDAO` |
| Modelo | `model`, `model.dto` | Entidades JPA de las 18 tablas, formularios y respuestas |

Transversales: `config` (seguridad, usuario autenticado, logs por petición), `exception` (manejo de errores),
`util` (QR, PDF, Excel, formatos), `constant` (permisos, estados, rutas).

## Seguridad: dos formas de entrar

| | Páginas web | API REST (`/api/v1/**`) |
|---|---|---|
| Login | Formulario `/login` (Spring Security) | `POST /api/v1/auth/login` → JWT |
| Sesión | Cookie de sesión, 30 min sin actividad | Token en `Authorization: Bearer`, vence a los 30 min |
| CSRF | Activo (Thymeleaf agrega el token con `th:action`) | No aplica (sin cookies) |
| Errores | Páginas con el diseño del sistema | JSON `{ "error": { "codigo", "mensaje", "detalle" } }` |

En los dos casos los permisos del rol (`rol_permiso`) se convierten en *authorities* y cada controlador
los exige con `@PreAuthorize`. Lo exclusivo de un rol (cobro mensual del Administrador) usa `ROL_ADMINISTRADOR`.

## Flujo de una petición que escribe

```mermaid
sequenceDiagram
    participant N as Navegador
    participant C as Controller
    participant S as Service
    participant D as PostgreSQL
    N->>C: POST /asignaciones (sesión + token CSRF)
    C->>C: @PreAuthorize ASIG_CREAR · @Valid del formulario
    C->>S: asignar(datos)
    S->>D: BEGIN
    S->>D: set_config('app.id_usuario', '2', true)<br/>set_config('app.id_empresa_soporte', '1', true)<br/>set_config('app.ip', '190.x.x.x', true)
    S->>D: INSERT INTO asignaciones (...)
    D->>D: trg_asignaciones_before: valida estado y empresa
    D->>D: trg_asignaciones_after: equipo → ASIGNADO + movimiento
    D->>D: trg_aud_asignaciones: fila en auditoria
    S->>D: COMMIT
    C-->>N: redirect a la ficha del equipo + mensaje
```

El `set_config(..., true)` solo dura hasta el final de la transacción; por eso cada servicio que escribe llama a
`ContextoOperacion.paraEscritura()` dentro de su `@Transactional`. Así la auditoría queda con el usuario y la IP.

## Variables de entorno

| Variable | Ejemplo | Para qué |
|---|---|---|
| `DATABASE_URL` | `jdbc:postgresql://localhost:5432/hols_activos` | Conexión JDBC. En Render no se usa: el perfil `prod` la arma con `DB_HOST`, `DB_PORT` y `DB_NAME` |
| `DATABASE_USER` / `DATABASE_PASSWORD` | `hols_app` / ... | Usuario de mínimo privilegio |
| `JWT_SECRET` | cadena aleatoria de 32+ caracteres | Firmar los tokens de la API |
| `JWT_EXPIRES_MIN` | `30` | Vigencia del token (RNF-S05) |
| `STORAGE_TIPO` / `STORAGE_DIR` | `local` / `./almacenamiento` | Dónde se guardan los archivos |
| `QR_BASE_URL` | `https://hols-activos.onrender.com/q/` | URL que se codifica en cada QR (+ `codigo_qr`). Vacía = la dirección con la que se abrió el sistema |
| `FRONTEND_URL` | `https://otra-app.example` | Orígenes permitidos (CORS) para la API |
| `PORT` | `8080` | Puerto (Render lo asigna solo: 10000) |
| `MONITOREO_USUARIO` / `MONITOREO_CLAVE` | `prometheus` / ... | Usuario y clave con los que Prometheus lee `/actuator/prometheus` |
| `SPRING_PROFILES_ACTIVE` | `prod` | En producción los logs van solo a consola |

En local se leen del archivo `.env` (lo crea `scripts/preparar-bd-local.ps1`).

## Estructura del proyecto

```
HOLS-Systems-Activos-TI/
├── pom.xml
├── README.md
├── database/                 # 01 esquema · 02 datos de prueba · 03 usuario hols_app · 04 clientes de ejemplo
├── docs/                     # esta documentación
├── scripts/                  # preparar-bd-local.ps1 · crear-certificado-local.ps1
├── monitoreo/                # prometheus.yml · alertas.yml · tablero de Grafana · iniciar-monitoreo.ps1
├── Dockerfile · render.yaml  # despliegue en Render (ver DESPLIEGUE.md)
└── src/
    ├── main/java/com/hols/activos/
    │   ├── controller/web/   # Panel, Equipo, FichaEquipo, Asignacion, Cliente, Escanear, Reporte, Usuario, Auditoria, Login
    │   ├── controller/api/   # mismos módulos en JSON (/api/v1)
    │   ├── service/          # EquipoService, EquipoConsultaService, AsignacionService, ActaService, DocumentoService...
    │   ├── dao/              # *DAO (Spring Data) · ArchivoDAO + ArchivoDAOLocal · SesionBdDAO
    │   ├── model/ + dto/     # entidades JPA y formularios/respuestas
    │   ├── config/ exception/ util/ constant/
    ├── main/resources/
    │   ├── templates/        # una carpeta por módulo + fragments/layout.html (menú y piezas comunes)
    │   ├── static/           # css/hols.css · js/app.js · js/escanear.js
    │   └── application.properties · logback-spring.xml
    └── test/java/            # JUnit 5 + Mockito + MockMvc
```

## Cómo levantar el proyecto en local

1. Instalar JDK 21 y PostgreSQL 16 o superior.
2. Ejecutar `scripts/preparar-bd-local.ps1`: crea la BD, carga los scripts, crea `hols_app` y el `.env`.
3. `./mvnw spring-boot:run` y abrir http://localhost:8080 (o `PORT=8081` si el 8080 está ocupado).
4. Entrar con `coordinador@hols.test` / `Hols2026*`.

> **Ojo:** `HS_BD_01_esquema.sql` borra y vuelve a crear las tablas. No se debe correr en producción.

## Despliegue

| Paso | Dónde | Detalle |
|---|---|---|
| 1 | Render | New → Blueprint con este repositorio: `render.yaml` crea la BD `hols-activos-bd` y el servicio web Docker `hols-activos` |
| 2 | Render | Llenar `DATABASE_PASSWORD`, `MONITOREO_CLAVE` y `FRONTEND_URL`; `JWT_SECRET` la genera Render |
| 3 | PC | Cargar con `psql` y la External Database URL los scripts 01 y 03 (03 con la clave de `hols_app`), con `PGCLIENTENCODING=UTF8` |
| 3b | Archivos | El disco del contenedor se borra en cada despliegue: para conservar actas y fotos, pasar a Supabase Storage (nueva implementación de `ArchivoDAO`) |
| 4 | QR | Definir `QR_BASE_URL` con la URL pública **antes** de imprimir etiquetas |
| 5 | Pruebas | Correr los scripts 02 y 04 solo en el ambiente de pruebas, nunca en producción |

## Convenciones del equipo

- Ramas: `main` (estable), `develop`, y `feature/<modulo>-<descripcion>`.
- Commits cortos en español e infinitivo: `agregar endpoint de devolución`.
- SQL siempre con **parámetros**. Nunca concatenar texto del usuario.
- `snake_case` en la BD y en el JSON de la API (`id_equipo`); `camelCase` en Java y en los formularios.
- Fechas en ISO 8601 con zona horaria; en pantalla siempre en hora de Lima.
