# HOLS Activos · Sistema Web de Gestión y Control de Activos TI

**Proyecto:** HS-2026-009 · HOLS SYSTEMS PERÚ S.A.C.
**Curso:** Integrador I: Sistemas – Software · UTP · Grupo 06 · Sección 39152 · Docente: Mag. Ing. Marco Antonio Flores Torres

| | |
|---|---|
| 🌐 Sistema publicado | https://hols-activos.onrender.com (la primera carga tarda ~1 min si estaba dormido) |
| 🎥 Video de la exposición | [youtu.be/VdpcrTZKlFw](https://youtu.be/VdpcrTZKlFw) |
| 📄 Informe final | [docs/informe/HOLS_Informe_Final.pdf](docs/informe/HOLS_Informe_Final.pdf) |
| 📚 Documentación | [docs/README.md](docs/README.md) (planes, diagramas, prototipo, seguridad) |
| 🏷️ Versión | `v1.0.0` |

## El problema que resuelve

HOLS SYSTEMS PERÚ entrega, recoge y repara los equipos de cómputo de unas diez empresas cliente. El control se
llevaba en varios Excel, carpetas de OneDrive y actas en Word: ubicar un equipo tomaba de 5 a 15 minutos, las actas
no quedaban ligadas al equipo y no había un historial confiable de quién tuvo qué.

**HOLS Activos** es una plataforma web multiempresa donde cada empresa de soporte TI administra los equipos de sus
clientes: registro con código y QR único, asignación y devolución con acta en PDF, historial inmutable,
auditoría de todas las operaciones y reportes en pantalla, Excel y PDF. Un equipo se encuentra en menos de 3 segundos.

## Integrantes

| Integrante | Rol | GitHub |
|---|---|---|
| Carlos José Mera Ticona | Project Manager | `CarlosJMT` |
| Carlos Alberto Mera Ticona | Full Stack / Arquitectura | `cmera2026` |
| Álvaro Ramírez Crisóstomo | Base de datos | `ralvaroDev` |
| Josué David Trujillo Flores | Análisis y pruebas (QA) | `Wolf-coder882` |

## Capturas

| Panel principal | Ficha del equipo con QR |
|---|---|
| ![Panel](docs/capturas/01_panel.png) | ![Ficha](docs/capturas/02_ficha_equipo_qr.png) |
| **Nueva asignación** | **Acta de entrega (PDF)** |
| ![Asignación](docs/capturas/03_nueva_asignacion.png) | ![Acta](docs/capturas/04_acta_entrega.png) |
| **Reportes (Excel y PDF)** | **Usuarios y permisos por rol** |
| ![Reportes](docs/capturas/05_reportes.png) | ![Usuarios](docs/capturas/06_usuarios_permisos.png) |
| **Auditoría** | **Escanear QR desde el celular** |
| ![Auditoría](docs/capturas/07_auditoria.png) | <img src="docs/capturas/08_movil_escanear.png" width="260" alt="Escanear QR"> |

## Tecnologías

| Capa | Tecnología |
|---|---|
| Lenguaje y framework | Java 21 · Spring Boot 4.1 (Spring MVC, Spring Security, Spring Data JPA, Bean Validation) |
| Vista | Thymeleaf + HTML/CSS/JS propios (diseño del prototipo UX/UI, responsive) |
| Base de datos | PostgreSQL 16+ en local · PostgreSQL 18 en Render |
| Despliegue y monitoreo | Docker · Render · Spring Boot Actuator + Micrometer · Prometheus · Grafana |
| Librerías | Google Guava · Apache POI (Excel) · Apache Commons Lang · Logback · ZXing (QR) · OpenPDF (actas y reportes) |
| Pruebas | JUnit 5 · Mockito · Spring MockMvc · H2 · JaCoCo |
| Seguridad | OWASP ZAP · Burp Suite · SonarQube · OWASP Dependency-Check |
| Build | Maven (Maven Wrapper `mvnw`) |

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
scripts/            preparar-bd-local.ps1, respaldar-bd.ps1, crear-certificado-local.ps1
monitoreo/          Prometheus, Grafana y reglas de alerta
docs/               Informe final, planes, diagramas, prototipo, capturas y reportes de seguridad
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
.\mvnw test      # solo las pruebas
.\mvnw verify    # pruebas + cobertura (falla si baja del 70 %)
```

Resultado: **286 pruebas, 0 fallos** (JUnit 5, Mockito, MockMvc y H2). La cobertura de JaCoCo (**75,4 %** de líneas)
queda en `target/site/jacoco/index.html`. Los casos de prueba están en [docs/CASOS_DE_PRUEBA.md](docs/CASOS_DE_PRUEBA.md)
y las pruebas de seguridad (OWASP ZAP, Burp Suite, SonarQube, Dependency-Check) en [docs/SEGURIDAD.md](docs/SEGURIDAD.md).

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

## Control de versiones

GitFlow: `main` (versión estable, se despliega sola en Render) ← `develop` (integración) ← ramas `feature/*`,
que entran por Pull Request revisado. La versión final está marcada con el tag `v1.0.0`. Detalle en [docs/GIT.md](docs/GIT.md).

## Notas

- Sistema publicado: https://hols-activos.onrender.com (Render, plan gratis: se duerme tras 15 min sin uso).
- Los archivos (actas, facturas, fotos) se guardan en `./almacenamiento`. En Render el disco se borra en cada
  despliegue: para conservarlos hay que pasar a Supabase Storage (nueva implementación de `ArchivoDAO`).
- Los roles y permisos (`roles`, `rol_permiso`) son globales en el esquema: un cambio en la matriz aplica a todas
  las empresas de soporte.
