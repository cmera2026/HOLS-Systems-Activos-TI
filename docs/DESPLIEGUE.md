# Despliegue en Render

El sistema se publica en **Render** como contenedor Docker, con su base PostgreSQL en el mismo Render.
El HTTPS lo pone Render; la app solo recibe HTTP interno y lo sabe por las cabeceras `X-Forwarded-*`.

```mermaid
flowchart LR
    U[Usuarios<br/>navegador / celular] -- HTTPS --> R[Render<br/>proxy con certificado]
    R -- HTTP interno --> APP[Contenedor Docker<br/>Spring Boot perfil prod]
    APP -- usuario hols_app --> DB[(Render PostgreSQL<br/>hols_activos)]
    P[Prometheus en la PC del equipo] -- HTTPS + usuario/clave --> R
    G[Grafana] --> P
```

## Archivos

| Archivo | Para qué |
|---|---|
| `Dockerfile` | Compila con `mvnw clean package` y arranca `java -jar` con un usuario sin privilegios |
| `.dockerignore` | Deja fuera `.env`, certificados, `target/`, logs y presentaciones |
| `render.yaml` | Crea la BD y el servicio web (Blueprint) |
| `application-prod.properties` | Ajustes de producción **sin claves**: todo llega por variables |

## Pasos

1. Render → **New → Blueprint** → elegir el repositorio. Crea `hols-activos-bd` y `hols-activos`.
2. Cargar el esquema desde la PC con la *External Database URL* de la BD (panel de Render → Connect).
   Antes, `$env:PGCLIENTENCODING = "UTF8"`: sin eso la consola de Windows manda las tildes mal
   (salía "PERÃš"). Las redes de empresa suelen bloquear el puerto 5432; con los datos del celular sí conecta.
   ```
   psql "<External Database URL>" -f database/HS_BD_01_esquema.sql
   psql "<External Database URL>" -f database/HS_BD_02_datos_prueba.sql
   psql "<External Database URL>" -v clave='<clave de hols_app>' -f database/HS_BD_03_usuario_app.sql
   ```
3. En el servicio → **Environment**, llenar las variables marcadas como `sync: false`:
   `DATABASE_PASSWORD` (la misma clave de `hols_app`), `MONITOREO_CLAVE` y `FRONTEND_URL`.
   `JWT_SECRET` la genera Render.
4. **Manual Deploy**. Cuando `/actuator/health` responde `UP`, Render deja pasar el tráfico.

## Variables

| Variable | Origen |
|---|---|
| `SPRING_PROFILES_ACTIVE=prod` | `render.yaml` |
| `DB_HOST`, `DB_PORT`, `DB_NAME` | Render, desde la BD |
| `DATABASE_USER=hols_app` / `DATABASE_PASSWORD` | Panel de Render |
| `JWT_SECRET` | Render la genera al azar |
| `MONITOREO_USUARIO` / `MONITOREO_CLAVE` | Panel de Render; Prometheus usa la misma |

## Límites del plan gratis

- El servicio se duerme tras 15 minutos sin visitas; la primera petición tarda ~1 minuto en despertarlo.
- La BD gratis vence a los 30 días (esta vence el 24/12/2026).
- El disco del contenedor se borra en cada despliegue: los archivos subidos (actas, fotos) no quedan guardados.

## Monitoreo

- `/actuator/health`: público, lo usa Render para saber si la app vive.
- `/actuator/prometheus`, `/actuator/metrics`, `/actuator/info`: piden usuario y clave (HTTP Basic).
- Cualquier otro endpoint de Actuator no está expuesto.
- Logs: en Render salen por consola (pestaña *Logs*); en local además van a `logs/hols-activos.log`,
  rotando cada día o cada 10 MB, 15 días y 200 MB como máximo.
