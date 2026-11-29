# Plan del proyecto · HOLS Activos (HS-2026-009)

Resumen de la planificación con PMBOK: Project Charter, EDT/WBS y cronograma con hitos.
El detalle está en `Project_Charter_Proyecto_HS.docx` y `Gantt_Activos_Proyecto_HS_TI.xlsx`.

## 1. Project Charter (resumen)

| Elemento | Contenido |
|---|---|
| Proyecto | Sistema web de gestión y control de activos TI multicliente (HS-2026-009) |
| Patrocinador | Christian Ocampo · Gerente de HOLS SYSTEMS PERÚ S.A.C. (aprueba los entregables) |
| Asesor académico | Mag. Ing. Marco Antonio Flores Torres · Curso Integrador I (revisa y evalúa) |
| Project Manager | Carlos José Mera Ticona |
| Problema | El control de equipos en Excel, actas en Word y llamadas toma ~30 min por equipo y pierde la trazabilidad |
| Objetivo | Pasar de búsquedas de 5–15 minutos a menos de 3 segundos con un QR por equipo, separando los datos de cada cliente |
| Restricciones | Sin presupuesto de hosting pago; 4 integrantes que estudian y trabajan; fecha de sustentación fija; herramientas gratuitas |
| Equipo | Carlos José (PM) · Carlos Alberto (Full Stack / Arquitectura) · Álvaro (BD) · Josué (Análisis y pruebas) |

### Riesgos (eventos inciertos, no restricciones)

| Prob. | Impacto | Riesgo | Respuesta |
|---|---|---|---|
| Media | Alto | Retraso de un hito porque un integrante no entrega a tiempo | Responsable y respaldo por tarea; revisión semanal del Gantt |
| Media | Alto | Fuga de datos entre empresas por un error en una consulta | Filtro por empresa en cada consulta y pruebas de acceso entre empresas |
| Media | Alto | Vulnerabilidades en librerías o en el login | OWASP Top 10, Dependency-Check, ZAP y bloqueo tras 5 intentos |
| Media | Medio | Cambios de alcance pedidos por el cliente | Cada cambio lo aprueba el patrocinador antes de incluirlo |
| Baja | Alto | Pérdida del código o de la base de datos | Git + GitHub y backups de la BD (ver `MANTENIMIENTO.md`) |
| Media | Medio | Los usuarios no adoptan el sistema | Validar pantallas con usuarios, app en el celular y capacitación |

## 2. EDT / WBS

```
1. HOLS Activos (HS-2026-009)
├── 1.1 Gestión del proyecto
│   ├── 1.1.1 Project Charter
│   ├── 1.1.2 Lean Canvas
│   ├── 1.1.3 Cronograma (Gantt) y seguimiento
│   └── 1.1.4 Control de versiones (GitHub, GitFlow)
├── 1.2 Análisis
│   ├── 1.2.1 Entrevistas y actas de reunión
│   ├── 1.2.2 Plan de toma de requerimientos (RF, RNF, CU-01 a CU-18)
│   └── 1.2.3 Prototipo inicial (wireframes de baja fidelidad)
├── 1.3 Diseño
│   ├── 1.3.1 Procesos BPMN AS-IS y TO-BE
│   ├── 1.3.2 Base de datos multiempresa (lógico, físico, diccionario)
│   ├── 1.3.3 Diagrama de clases y arquitectura MVC + DAO
│   ├── 1.3.4 Prototipo UX/UI de alta fidelidad
│   └── 1.3.5 Mapa de reportes
├── 1.4 Desarrollo
│   ├── 1.4.1 Equipos y código QR (CU-01 a CU-06)
│   ├── 1.4.2 Asignaciones, devoluciones y actas PDF (CU-07 a CU-11)
│   ├── 1.4.3 Reportes en pantalla, Excel y PDF (CU-12 a CU-14)
│   ├── 1.4.4 Seguridad: login, usuarios, roles y permisos (CU-15 a CU-17)
│   ├── 1.4.5 Auditoría (CU-18)
│   └── 1.4.6 App en el celular (PWA) y API REST
├── 1.5 Pruebas
│   ├── 1.5.1 Pruebas unitarias e integración (JUnit 5, Mockito, H2, JaCoCo)
│   ├── 1.5.2 Pruebas de seguridad (OWASP ZAP, Burp Suite, SonarQube)
│   └── 1.5.3 Pruebas de aceptación (UAT con el cliente)
├── 1.6 Despliegue y operación
│   ├── 1.6.1 Despliegue en Render (Docker, perfil prod)
│   ├── 1.6.2 Plan de monitoreo (Actuator, Prometheus, Grafana)
│   └── 1.6.3 Plan de mantenimiento y backups
└── 1.7 Cierre
    ├── 1.7.1 Manual de usuario y documentación técnica
    ├── 1.7.2 Informe final
    └── 1.7.3 Sustentación y video
```

## 3. Cronograma e hitos

| Hito | Fecha | Avance del curso | Aprueba | Estado |
|---|---|---|---|---|
| Aprobación del Charter | 31/08/2026 | 30 % (APF1) | Christian Ocampo | ✔ Cumplido |
| Aprobación de requisitos | 21/09/2026 | — | Christian Ocampo | ✔ Cumplido |
| Aprobación del diseño | 11/10/2026 | 50 % (APF2) | Christian Ocampo | ✔ Cumplido |
| MVP funcional | 05/11/2026 | 70 % (APF3) | Carlos Alberto | ✔ Cumplido |
| Pruebas y seguridad | 18/11/2026 | 80 % | Josué | ✔ Cumplido |
| Despliegue y monitoreo | 25/11/2026 | 90 % | Carlos Alberto | ✔ Cumplido |
| Sustentación final | 07/12/2026 | 100 % (PROY) | Todo el equipo | Pendiente |
| Cierre del proyecto | 08/12/2026 | — | Todo el equipo | Pendiente |

## 4. Estado por fase (Gantt)

| Fase | Avance |
|---|---|
| 1. Gestión e inicio | 100 % |
| 2. Análisis y requisitos | 100 % |
| 3. Diseño de BD y arquitectura | 100 % |
| 4. Desarrollo | 100 % |
| 5. Pruebas y ajustes | Pruebas funcionales y de seguridad 100 % · carga 30 % · UAT 20 % |
| 6. Sustentación | Documentación 80 % · despliegue 100 % · sustentación pendiente |
