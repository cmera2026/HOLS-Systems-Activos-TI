# HOLS Activos · Sistema Web de Gestión y Control de Activos TI

**Proyecto:** HS-2026-009 · HOLS SYSTEMS PERÚ
**Curso:** Integrador I: Sistemas – Software · UTP · Docente: Mg. Marco Antonio Flores Torres
**Equipo:** Carlos José Mera Ticona (PM) · Carlos Alberto Mera Ticona (Full Stack / Arquitectura) · Álvaro Ramírez Crisóstomo (BD) · Josué David Trujillo Flores (Análisis y pruebas)

Plataforma web multi-tenant donde cada empresa de soporte TI administra los equipos de sus clientes:
registro con código y QR único, asignación y devolución con acta en PDF, historial inmutable,
auditoría de todas las operaciones y reportes en pantalla, Excel y PDF.

## Tecnologías

| Capa | Tecnología |
|---|---|
| Lenguaje y framework | Java 21 · Spring Boot 4.1 (Spring MVC, Spring Security, Spring Data JPA, Bean Validation) |
| Vista | Thymeleaf + HTML/CSS/JS propios (diseño del prototipo UX/UI, responsive) |
| Base de datos | PostgreSQL 16+ en local · PostgreSQL 18 en Render |
| Despliegue y monitoreo | Docker · Render · Spring Boot Actuator + Micrometer · Prometheus · Grafana |
| Librerías | Google Guava · Apache POI (Excel) · Apache Commons Lang · Logback · ZXing (QR) · OpenPDF (actas y reportes) |
| Pruebas | JUnit 5 · Mockito · Spring MockMvc |

## Arquitectura (MVC + DAO + SOLID)

Igual que en el laboratorio de la Semana 9, cada capa tiene una sola responsabilidad:

```
Vista (templates/)  →  Controlador (controller/)  →  Servicio (service/)  →  DAO (dao/)  →  PostgreSQL
                                                         reglas de negocio     Spring Data JPA
```

```
src/main/java/com/hols/activos/
├── controller/
│   ├── web/        @Controller: devuelven vistas Thymeleaf (login con sesión)
│   └── api/        @RestController: API REST /api/v1 en JSON (con JWT, para la app móvil u otros clientes)
├── service/        Reglas de negocio, transacciones y multi-tenant (probadas con TDD)
├── dao/            Acceso a datos: interfaces Spring Data (el Repository cumple el rol del DAO)
│                   y ArchivoDAO / ArchivoDAOLocal (interfaz + implementación, como ProductoDAO / ProductoDAOJdbc)
├── model/          Entidades JPA de las 18 tablas · model/dto: formularios y respuestas
├── config/         Seguridad (sesión web + JWT), usuario autenticado, filtro de logs
├── exception/      Errores de negocio y manejadores (JSON para la API, páginas para la web)
├── util/           QR, actas PDF, Excel, reportes PDF, formato para las vistas
└── constant/       Permisos, estados, códigos de error, rutas
src/main/resources/
├── templates/      Vistas por módulo: equipos/, asignaciones/, clientes/, reportes/, usuarios/, auditoria/...
├── static/         css/hols.css, js/app.js, js/escanear.js
└── application.properties, logback-spring.xml
src/test/java/      Pruebas de servicios, controladores y utilidades
database/           Scripts SQL (01 esquema, 02 datos de prueba, 03 usuario de la app, 04 clientes de ejemplo)
scripts/            preparar-bd-local.ps1
```

**SOLID aplicado:** responsabilidad única (por ejemplo `EquipoService` escribe y `EquipoConsultaService` consulta),
inversión de dependencias (los servicios dependen de interfaces: `ArchivoDAO`, `SesionUsuario`, los DAO de Spring Data),
abierto/cerrado (cambiar a Supabase Storage es agregar otra implementación de `ArchivoDAO`, sin tocar los servicios).

## Requisitos

- JDK 21 (`java -version`)
- PostgreSQL 16 o superior en ejecución
- No hace falta instalar Maven: el proyecto trae `mvnw` (Maven Wrapper)

## Instalación local

**1. Base de datos.** Desde la carpeta del proyecto, en PowerShell:

```bash
powershell -ExecutionPolicy Bypass -File scripts\preparar-bd-local.ps1
```

El script pide la contraseña de `postgres` y:
- crea la BD `hols_activos` y carga `database/HS_BD_01_esquema.sql`, `02_datos_prueba` y `04_clientes_ejemplo`;
- crea el usuario `hols_app` con mínimo privilegio (`03_usuario_app`) y una contraseña aleatoria;
- genera el archivo `.env` con la conexión como `hols_app` (el `.env` no se sube a git).

> El script 01 borra y vuelve a crear las tablas. No usarlo contra una BD con datos reales.

**2. Ejecutar la aplicación**

```bash
.\mvnw spring-boot:run
```

Abrir http://localhost:8080. Si el puerto 8080 está ocupado:

```bash
$env:PORT=8081; .\mvnw spring-boot:run
```

Con HTTPS en local (certificado propio, ver [docs/SEGURIDAD.md](docs/SEGURIDAD.md)):

```bash
powershell -ExecutionPolicy Bypass -File scripts\crear-certificado-local.ps1
$env:SPRING_PROFILES_ACTIVE="https"; .\mvnw spring-boot:run
```

y abrir https://localhost:8443.

**3. Pruebas**

```bash
.\mvnw test
```

## Usuarios de prueba

Contraseña de todos: **`Hols2026*`**

| Correo | Rol | Puede |
|---|---|---|
| `admin@hols.test` | Administrador | Usuarios y roles, permisos, clientes, cobro mensual |
| `coordinador@hols.test` | Coordinador | Registrar y editar equipos, asignar, actas, documentos, clientes, reportes |
| `gerente@hols.test` | Gerente | Consultar equipos, historial y reportes |
| `tecnico1@hols.test` · `tecnico2@hols.test` | Técnico | Escanear QR, registrar devoluciones, cambiar estado, subir documentos |
| `auditor@hols.test` | Auditor | Solo la auditoría (lectura) |

## Pantallas

| Ruta | Pantalla |
|---|---|
| `/login` | Inicio de sesión |
| `/` | Panel con indicadores, últimos movimientos y garantías vencidas |
| `/equipos` · `/equipos/nuevo` · `/equipos/{id}` · `/equipos/{id}/editar` | Buscador, registro, ficha (QR, historial, documentos, cambio de estado) y edición |
| `/asignaciones` · `/asignaciones/nueva` · `/asignaciones/{id}/devolucion` | Asignaciones, nueva entrega y devolución (vista móvil) |
| `/clientes` · `/clientes/{id}` | Empresas cliente y sus colaboradores |
| `/escanear` · `/q/{uuid}` | Lectura del QR con la cámara y enlace que va impreso en cada etiqueta |
| `/reportes` | Por cliente, por técnico e inventario; exportación Excel y PDF |
| `/usuarios` | Usuarios y matriz de permisos por rol |
| `/auditoria` | Registro de operaciones con el detalle de cada cambio |

La API REST está documentada en `docs/API.md` (`/api/v1`, autenticación con JWT).

## Variables de entorno

| Variable | Para qué | Valor local por defecto |
|---|---|---|
| `DATABASE_URL` | Conexión JDBC | `jdbc:postgresql://localhost:5432/hols_activos` |
| `DATABASE_USER` / `DATABASE_PASSWORD` | Usuario de la app (`hols_app`) | — |
| `JWT_SECRET` | Firma de los tokens de la API (mínimo 32 caracteres). **Obligatoria:** sin ella el sistema no arranca | — |
| `JWT_EXPIRES_MIN` | Vigencia del token | `30` |
| `STORAGE_TIPO` / `STORAGE_DIR` | Dónde se guardan los archivos | `local` / `./almacenamiento` |
| `QR_BASE_URL` | URL pública + `/q/` que va dentro de cada QR | `http://localhost:8080/q/` |
| `FRONTEND_URL` | Orígenes permitidos (CORS) para la API | `http://localhost:5500` |
| `PORT` | Puerto del servidor | `8080` |

En local se leen del archivo `.env`; en Render se cargan en *Environment* del servicio (ver [docs/DESPLIEGUE.md](docs/DESPLIEGUE.md)).

## Seguridad (checklist de la Sesión 17)

| Capa | Control |
|---|---|
| Vista | `th:text` escapa todo lo que viene de la BD; política CSP sin scripts en línea |
| Controlador | `@Valid` en los formularios, `@InitBinder` con campos permitidos, `@PreAuthorize` por permiso, token CSRF |
| Servicio | Reglas de negocio y aislamiento por empresa en el servidor; un recurso de otra empresa responde 404 |
| DAO | Consultas parametrizadas (Spring Data / JPA), sin concatenar texto del usuario |
| Base de datos | Usuario `hols_app` con mínimo privilegio; contraseñas con BCrypt; triggers que impiden editar historial y auditoría |
| Proyecto | Credenciales fuera del código (`.env`), logs sin datos sensibles, dependencias en versiones actuales |

## Notas

- Sistema publicado: https://hols-activos.onrender.com (Render, plan gratis: se duerme tras 15 min sin uso).
- Los archivos (actas, facturas, fotos) se guardan en `./almacenamiento`. En Render el disco se borra en cada
  despliegue: para conservarlos hay que pasar a Supabase Storage (nueva implementación de `ArchivoDAO`).
- Los roles y permisos (`roles`, `rol_permiso`) son globales en el esquema: un cambio en la matriz aplica a todas
  las empresas de soporte.
