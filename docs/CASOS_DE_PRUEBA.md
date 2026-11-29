# Casos de prueba · HOLS Activos

Plan y casos de prueba del sistema. Cada caso indica el caso de uso (CU) del Plan de Requerimientos,
la entrada, el resultado esperado, el obtenido y la prueba automatizada (JUnit 5) que lo verifica en cada build.

## 1. Plan de pruebas

| Nivel | Herramienta | Qué se prueba |
|---|---|---|
| Unitarias | JUnit 5 + Mockito | Reglas de negocio de cada servicio con la BD simulada |
| Integración | `@DataJpaTest` + H2 | Consultas reales: búsquedas, reportes, separación entre empresas |
| Controladores | MockMvc | Páginas y API con roles, permisos y respuestas HTTP |
| Seguridad | MockMvc + OWASP ZAP + Burp Suite | Control de acceso, fuerza bruta, token, cabeceras, inyección |
| Cobertura | JaCoCo | `mvnw verify` falla si baja del 70 % |
| Aceptación | Acta de UAT | 20 casos que ejecuta el cliente (Christian Ocampo) |

**Cómo ejecutarlas:** `mvnw test` (pruebas) · `mvnw verify` (pruebas + cobertura en `target/site/jacoco/index.html`).

**Resultado actual:** 286 pruebas, 0 fallos, 0 errores (1 omitida: la que necesita la BD real) · cobertura de líneas 75,4 %.

## 2. Casos de prueba

| ID | CU / Req. | Entrada | Resultado esperado | Resultado obtenido | Estado | Prueba automatizada |
|---|---|---|---|---|---|---|
| CP-01 | CU-15 Iniciar sesión | Correo y clave correctos en el formulario | Entra al panel | Entra al panel (302 → /) | ✔ Pasa | `SeguridadWebLoginTest` |
| CP-02 | CU-15 Iniciar sesión | 5 claves incorrectas y luego la correcta | Correo bloqueado 15 min; la correcta tampoco entra | Responde 429 CUENTA_BLOQUEADA | ✔ Pasa | `AuthServiceTest`, `IntentosLoginServiceTest` |
| CP-03 | CU-15 Iniciar sesión | Login sin token CSRF | Rechazado | 403 | ✔ Pasa | `SeguridadWebLoginTest` |
| CP-04 | CU-01 Registrar equipo | Equipo con serie y modelo válidos | Se guarda y se encuentra por ID en su empresa | Encontrado | ✔ Pasa | `EquipoDAOTest` |
| CP-05 | CU-01 Registrar equipo | Serie ya registrada en la misma empresa | Se detecta como repetida | Detectada | ✔ Pasa | `EquipoDAOTest` |
| CP-06 | CU-02 Buscar equipo | Texto de la serie en minúsculas | Encuentra el equipo sin importar mayúsculas | Encontrado | ✔ Pasa | `EquipoConsultaServiceIntegracionTest` |
| CP-07 | CU-02 Buscar equipo | `' OR '1'='1` en el buscador | 0 equipos de más (sin inyección SQL) | 0 resultados extra | ✔ Pasa | `EquipoConsultaServiceIntegracionTest` |
| CP-08 | CU-03 Ver detalle | Ficha de un equipo de otra empresa | No existe para el usuario (404) | No encontrado | ✔ Pasa | `EquipoConsultaServiceIntegracionTest`, `EquipoDAOTest` |
| CP-09 | CU-04 Código QR | Escanear el QR de un equipo propio | Abre la ficha correcta | Ficha correcta | ✔ Pasa | `EquipoConsultaServiceIntegracionTest` |
| CP-10 | CU-04 Código QR | QR de un equipo de otra empresa | No abre nada | Vacío | ✔ Pasa | `EquipoConsultaServiceIntegracionTest` |
| CP-11 | CU-07 Registrar asignación | Equipo disponible, cliente y técnico válidos | Asignación creada | 201 Created | ✔ Pasa | `AsignacionControllerTest` |
| CP-12 | CU-07 Registrar asignación | Equipo que está en reparación | No permite asignar | 409 Conflict | ✔ Pasa | `AsignacionServiceTest`, `AsignacionControllerTest` |
| CP-13 | CU-08 Acta de entrega | GET acta.pdf de una asignación | Descarga el PDF con su nombre | PDF devuelto | ✔ Pasa | `AsignacionControllerTest` |
| CP-14 | CU-09 Registrar devolución | Devolución con estado «Con falla» | El equipo pasa a En reparación | En reparación | ✔ Pasa | `AsignacionControllerTest` |
| CP-15 | CU-12 Reporte de inventario | Reporte sin filtros | Solo la empresa propia, con totales por estado | Correcto | ✔ Pasa | `ReporteServiceIntegracionTest` |
| CP-16 | CU-12 Reporte de inventario | Exportar a Excel y a PDF | Archivos .xlsx y .pdf reales | Generados | ✔ Pasa | `ReporteServiceIntegracionTest` |
| CP-17 | CU-14 Reporte por cliente | Filtro por cliente y tipo de equipo | Solo esos equipos | Correcto | ✔ Pasa | `ReporteServiceIntegracionTest` |
| CP-18 | CU-16 Gestionar usuarios | Crear usuario con contraseña de menos de 8 caracteres | Rechazado | 400 | ✔ Pasa | `UsuarioControllerTest`, `PoliticaPasswordTest` |
| CP-19 | CU-16 Gestionar usuarios | Listar usuarios | Lista sin exponer la contraseña | Sin contraseña | ✔ Pasa | `UsuarioControllerTest` |
| CP-20 | CU-17 Permisos | Cambiar la matriz sin PERMISO_GESTIONAR | Rechazado | 403 | ✔ Pasa | `UsuarioControllerTest` |
| CP-21 | RNF-S01 API | Llamar a la API sin token | No entrega datos | 401 en JSON | ✔ Pasa | `SeguridadApiTest` |
| CP-22 | RNF-S01 API | Token falsificado o vencido | Rechazado | 401 | ✔ Pasa | `SeguridadApiTest` |
| CP-23 | RNF-S06 Multiempresa | Usuario de otra empresa lista equipos | Solo ve los de su empresa | Correcto | ✔ Pasa | `EquipoConsultaServiceIntegracionTest`, `UsuarioDAOTest` |
| CP-24 | Monitoreo | GET /actuator/prometheus sin clave | Métricas cerradas | 401 | ✔ Pasa | `MonitoreoActuatorTest` |
| CP-25 | Monitoreo | Bloqueo de un correo por fuerza bruta | El log muestra c***@hols.test, no el correo | Enmascarado | ✔ Pasa | `IntentosLoginServiceTest`, `DatosPersonalesTest` |

## 3. Evidencia

- Reporte de JaCoCo: `target/site/jacoco/index.html` (75,4 % de líneas cubiertas).
- Pruebas de seguridad (OWASP ZAP, Burp Suite, SonarQube): `docs/SEGURIDAD.md`.
- Pruebas de aceptación con el cliente: `HS_Acta_UAT_HOLS_Activos.docx`.
