# Plan de mantenimiento · HOLS Activos

Cómo se mantiene el sistema después de publicarlo: tipos de mantenimiento, respaldo de la base de datos,
tareas programadas y scripts. Complementa al plan de monitoreo (`HS_Plan_Monitoreo_HOLS_Activos.docx`):
el monitoreo avisa que algo pasa; el mantenimiento define qué se hace y cada cuánto.

## 1. Tipos de mantenimiento

| Tipo | Qué es | Ejemplo real en HOLS Activos |
|---|---|---|
| Correctivo | Arreglar una falla encontrada | La CSP permitía estilos en línea y un filtro de auditoría daba error 500 (OWASP ZAP): se corrigió y hoy responde 400 |
| Preventivo | Evitar fallas antes de que ocurran | Actualizar librerías con CVE (Tomcat 11.0.24 → 11.0.25), respaldo diario de la BD, rotación de logs |
| Adaptativo | Ajustar el sistema a un entorno nuevo | Pasar de local a Render: perfil `prod`, Docker, variables de entorno, script 03 sin superusuario |
| Perfectivo | Mejorar lo que ya funciona | Enmascarar el correo en los logs (Ley N.° 29733), instalar la app en el celular (PWA) |

## 2. Política de respaldos de la base de datos

| Regla | Valor |
|---|---|
| Qué se respalda | Toda la BD `hols_activos` (esquema y datos), con `pg_dump` en formato propio de PostgreSQL |
| Frecuencia | Diario a las 02:00, y además antes de cada despliegue importante |
| Retención | 7 respaldos diarios; el script borra solo los de más de 7 días |
| Dónde se guarda | Carpeta `respaldos/` fuera del servidor (no se sube a GitHub) |
| Verificación | El script comprueba con `pg_restore --list` que el respaldo trae las tablas principales |
| Prueba de restauración | Una vez al mes se restaura en una BD de prueba (ver punto 4) |
| Objetivos | RPO (pérdida máxima): 24 h · RTO (tiempo para volver a operar): menos de 4 h |
| Responsable | Álvaro Ramírez (BD) · suplente: Carlos Alberto Mera |

**Por qué hace falta:** el plan gratis de Render no guarda respaldos automáticos y la base gratis vence el 24/12/2026.
Sin `pg_dump`, al vencer se perderían todos los datos.

## 3. Script de respaldo: `scripts/respaldar-bd.ps1`

```powershell
# Respaldo manual
.\scripts\respaldar-bd.ps1 -Url "postgresql://usuario:clave@host:5432/hols_activos"

# Tarea programada diaria a las 02:00 (Windows)
schtasks /Create /TN "HOLS respaldo BD" /SC DAILY /ST 02:00 /TR "powershell -File C:\ruta\scripts\respaldar-bd.ps1"
```

En un servidor Linux propio, la misma tarea con cron:

```bash
# crontab -e
0 2 * * *  pg_dump -Fc "$HOLS_BD_URL" -f /respaldos/hols_$(date +\%Y\%m\%d_\%H\%M).dump
0 3 * * *  find /respaldos -name "hols_*.dump" -mtime +7 -delete
```

El script:
1. Hace el respaldo con `pg_dump --format=custom` (comprimido).
2. Verifica que trae las tablas `equipos`, `asignaciones`, `usuarios` y `auditoria`.
3. Borra los respaldos de más de 7 días.

La URL de la BD nunca se escribe en el script: se pasa con `-Url` o con la variable `HOLS_BD_URL`.

## 4. Restaurar un respaldo

```powershell
createdb -U postgres hols_restaurada
pg_restore --no-owner -U postgres -d hols_restaurada respaldos\hols_activos_20261129_0200.dump
psql -U postgres -d hols_restaurada -c "SELECT count(*) FROM equipos;"
```

## 5. Tareas programadas y periódicas

| Tarea | Frecuencia | Cómo | Responsable |
|---|---|---|---|
| Respaldo de la BD | Diaria 02:00 | `respaldar-bd.ps1` con el Programador de tareas (o cron) | Álvaro |
| Borrar respaldos viejos | Diaria | El mismo script (retención de 7 días) | Álvaro |
| Rotación de logs | Diaria o a los 10 MB | Logback (`logback-spring.xml`): 15 días, tope 200 MB | Automático |
| Revisar el tablero y las alertas | Diaria | Grafana y Prometheus (ver plan de monitoreo) | Josué |
| Revisar librerías con CVE | Mensual | `mvnw dependency-check:check` (falla si hay CVSS ≥ 7) | Carlos Alberto |
| Probar una restauración | Mensual | Punto 4 de este documento | Álvaro |
| Pruebas y cobertura | En cada cambio | `mvnw verify` (286 pruebas, mínimo 70 % de cobertura) | Todo el equipo |

## 6. Scripts del proyecto

| Script | Para qué |
|---|---|
| `scripts/preparar-bd-local.ps1` | Crea la BD local, carga los scripts SQL, crea `hols_app` y el `.env` |
| `scripts/respaldar-bd.ps1` | Respaldo de la BD con verificación y retención |
| `scripts/crear-certificado-local.ps1` | Certificado HTTPS para probar en local |
| `monitoreo/iniciar-monitoreo.ps1` | Arranca Prometheus y Grafana |
| `database/HS_BD_01` a `HS_BD_04` | Esquema, datos de prueba, usuario de la app y clientes de ejemplo |
