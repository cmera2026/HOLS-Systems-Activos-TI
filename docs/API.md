# API REST

- Base: `/api/v1`
- Formato: JSON (salvo archivos PDF, Excel, PNG y subida de documentos con `multipart/form-data`).
- Autenticación: `Authorization: Bearer <token>` en todas las rutas excepto `POST /auth/login` y `GET /salud`.
- Cada ruta indica el **permiso** que exige (ver [SEGURIDAD.md](SEGURIDAD.md)).
- El tenant (`id_empresa_soporte`) **siempre sale del token**, nunca del body ni de la URL.

## Formato de errores

```json
{
  "error": {
    "codigo": "SERIE_DUPLICADA",
    "mensaje": "Esa serie ya está registrada como EQ-000001.",
    "detalle": { "campo": "numero_serie" }
  }
}
```

| HTTP | Cuándo |
|---|---|
| 400 | Falta un campo obligatorio o el formato es inválido |
| 401 | Sin token, token vencido (30 min sin actividad) o credenciales incorrectas |
| 403 | El rol no tiene el permiso de la ruta |
| 404 | El recurso no existe **o es de otra empresa** (no se revela que existe) |
| 409 | Duplicado o conflicto de estado (equipo ya asignado) |
| 422 | Una regla de negocio lo impide (mensaje del trigger) |

---

## Autenticación (CU-15)

### `POST /auth/login`

```json
{ "email": "coordinador@hols.test", "password": "Hols2026*" }
```

`200`

```json
{
  "token": "eyJhbGciOi...",
  "expira_en_min": 30,
  "usuario": {
    "id_usuario": 2, "nombres": "Sofía", "apellidos": "Medina",
    "rol": "COORDINADOR",
    "empresa": { "id_empresa_soporte": 1, "razon_social": "HOLS SYSTEMS PERÚ S.A.C." },
    "permisos": ["EQUIPO_VER", "EQUIPO_CREAR", "ASIG_CREAR", "REPORTE_VER", "..."]
  }
}
```

Errores: `401` con el mensaje "Correo o contraseña incorrectos" (el mismo para los dos casos) y `401` "Usuario inactivo".
Registra un `LOGIN` en `auditoria` y actualiza `usuarios.ultimo_acceso`.

### `POST /auth/logout`
Registra un `LOGOUT` en `auditoria`. `204`.

### `GET /auth/yo`
Devuelve el mismo objeto `usuario` del login. Sirve para refrescar la sesión.

---

## Equipos (SS-01)

| Método y ruta | Permiso | CU | Descripción |
|---|---|---|---|
| `GET /equipos` | EQUIPO_VER | CU-02, CU-13 | Buscar o listar con filtros |
| `GET /equipos/:id` | EQUIPO_VER | CU-03 | Ficha completa |
| `GET /equipos/qr/:codigo_qr` | EQUIPO_VER | CU-03, RC-05 | Ficha a partir del UUID leído en el QR |
| `POST /equipos` | EQUIPO_CREAR | CU-01 | Registrar equipo (genera código y QR) |
| `PATCH /equipos/:id` | EQUIPO_EDITAR | — | Editar especificaciones, garantía, costo, propietario (`id_cliente_propietario: 0` = stock propio) |
| `POST /equipos/:id/estado` | EQUIPO_ESTADO | CU-10 | Cambio manual de estado |
| `GET /equipos/:id/historial` | HISTORIAL_VER | CU-11 | Movimientos del equipo |
| `GET /equipos/:id/qr.png` | QR_GENERAR | CU-04 | Imagen del QR para imprimir |

### `GET /equipos?q=5440&estado=DISPONIBLE&tipo=1&cliente=2&pagina=1`

Todos los filtros son opcionales. `q` busca en código, serie y modelo.

```json
{
  "total": 1, "pagina": 1, "por_pagina": 50,
  "datos": [
    {
      "id_equipo": 1, "codigo_activo": "EQ-000001", "numero_serie": "DL5440-0001",
      "tipo_equipo": "Laptop", "marca": "Dell", "modelo": "Latitude 5440",
      "estado": "ASIGNADO",
      "cliente_propietario": "Distribuidora Norte S.A.C.",
      "cliente_asignado": "Distribuidora Norte S.A.C.",
      "colaborador_asignado": "María Gonzales Ríos",
      "garantia_vigente": true
    }
  ]
}
```

### `POST /equipos`

```json
{
  "id_modelo": 1,
  "numero_serie": "DL5440-0011",
  "id_cliente_propietario": null,
  "especificaciones": "i5-1335U, 16 GB RAM, 512 GB SSD",
  "fecha_compra": "2026-09-25",
  "costo_compra": 3899.90,
  "fecha_fin_garantia": "2029-09-25"
}
```

`201`

```json
{ "id_equipo": 11, "codigo_activo": "EQ-000011", "codigo_qr": "7f3c2a9e-51d0-4b6e-9c1a-2e8d04f6b3a1", "estado": "DISPONIBLE" }
```

Errores: `409 SERIE_DUPLICADA` y `422` si el cliente propietario es de otra empresa.

### `POST /equipos/:id/estado`

```json
{ "estado": "EN_REPARACION", "observacion": "Teclado dañado" }
```

Llama a `fn_cambiar_estado_equipo`. `422` si el equipo está `ASIGNADO` (hay que registrar la devolución) o `DESCARTADO` (estado final). No acepta `ASIGNADO`.

### `GET /equipos/:id/historial`

```json
[
  { "fecha": "2026-09-01T09:00:00-05:00", "tipo": "ASIGNACION", "estado_anterior": "DISPONIBLE", "estado_nuevo": "ASIGNADO", "usuario": "Sofía Medina", "observacion": "Entrega por ingreso de personal" },
  { "fecha": "2025-03-12T10:05:00-05:00", "tipo": "REGISTRO", "estado_anterior": null, "estado_nuevo": "DISPONIBLE", "usuario": "Sofía Medina", "observacion": "Registro inicial del equipo" }
]
```

---

## Documentos (CU-05, CU-06)

| Método y ruta | Permiso | Descripción |
|---|---|---|
| `GET /equipos/:id/documentos` | DOC_VER | Lista de documentos del equipo |
| `POST /equipos/:id/documentos` | DOC_SUBIR | Subir archivo (`multipart/form-data`) |
| `GET /documentos/:id/descarga` | DOC_VER | Descarga el archivo (con almacenamiento local). Con Supabase Storage devolvería una URL firmada de 5 minutos |

Campos del `POST`: `archivo` (PDF, JPG o PNG; máximo 10 MB), `id_tipo_documento`, `id_asignacion` (opcional, solo para actas) y `descripcion` (opcional).

El backend:

1. Valida el tipo y el tamaño **antes** de subir el archivo.
2. Lo guarda en Storage en `tenant-{id_empresa_soporte}/equipos/{id_equipo}/{uuid}-{nombre}`.
3. Inserta la fila en `documentos` con esa ruta.
4. Si el INSERT falla, borra el archivo subido para no dejar basura.

---

## Asignaciones (SS-02)

| Método y ruta | Permiso | CU | Descripción |
|---|---|---|---|
| `GET /asignaciones?activa=true&cliente=&tecnico=` | HISTORIAL_VER | CU-11 | Listar asignaciones |
| `POST /asignaciones` | ASIG_CREAR | CU-07 | Registrar asignación |
| `PATCH /asignaciones/:id/devolucion` | ASIG_DEVOLVER | CU-09 | Registrar devolución |
| `GET /asignaciones/:id/acta.pdf` | ACTA_GENERAR | CU-08 | Acta de entrega en PDF |
| `GET /asignaciones/:id/acta-devolucion.pdf` | ACTA_GENERAR | CU-09 | Acta de devolución en PDF (solo si ya fue devuelta) |

### `POST /asignaciones`

```json
{
  "id_equipo": 2,
  "id_cliente": 1,
  "id_colaborador": 2,
  "id_tecnico": 4,
  "fecha_asignacion": "2026-09-30T10:00:00-05:00",
  "ubicacion": "Almacén Callao · oficina de logística",
  "observaciones": "Reemplazo de laptop por renovación."
}
```

`id_usuario_registro` lo pone el backend a partir del token.

`201`

```json
{ "id_asignacion": 7, "estado_equipo": "ASIGNADO", "acta_url": "/api/v1/asignaciones/7/acta.pdf" }
```

Errores `422` (mensajes del trigger): "El equipo 2 no está DISPONIBLE, no se puede asignar.", "El cliente 4 no pertenece a la misma empresa de soporte que el equipo." y otros del mismo tipo.

### `PATCH /asignaciones/:id/devolucion`

```json
{ "condicion": "EN_REPARACION", "observaciones": "Pantalla rota" }
```

`condicion`: `DISPONIBLE` (operativo), `EN_REPARACION` (con falla) o `DESCARTADO` (irreparable). `200` con el estado final del equipo. `422` si la asignación ya estaba cerrada.

### `GET /asignaciones/:id/acta.pdf`

Genera el PDF con los datos de la asignación, el equipo, el cliente, el colaborador, el técnico y el QR (formato en la pantalla 07 del prototipo). Si se pide `?guardar=true`, además lo sube como documento `ACTA_ENTREGA` vinculado a la asignación.

---

## Clientes y colaboradores

| Método y ruta | Permiso |
|---|---|
| `GET /clientes` · `POST /clientes` · `PATCH /clientes/:id` | CLIENTE_GESTIONAR (GET también con EQUIPO_VER) |
| `GET /clientes/:id/colaboradores` · `POST /clientes/:id/colaboradores` | CLIENTE_GESTIONAR (GET también con ASIG_CREAR) |

No se borran clientes con equipos o asignaciones (la BD responde con `23503`). Se desactivan con `activo = false`.

## Catálogos

`GET /catalogos/tipos-equipo`, `/marcas`, `/modelos?marca=&tipo=`, `/estados`, `/tipos-documento`: cualquier usuario autenticado.

## Usuarios, roles y permisos (SS-04)

| Método y ruta | Permiso | CU |
|---|---|---|
| `GET /usuarios` · `POST /usuarios` · `PATCH /usuarios/:id` | USUARIO_GESTIONAR | CU-16 |
| `GET /roles` · `GET /roles/:id/permisos` | USUARIO_GESTIONAR | CU-16 |
| `PUT /roles/:id/permisos` | PERMISO_GESTIONAR | CU-17 |

`POST /usuarios` recibe la contraseña en texto una sola vez (por HTTPS). El backend guarda el hash bcrypt con costo 10 y **nunca** devuelve `password_hash`.

## Reportes (SS-03)

Ver [REPORTES.md](REPORTES.md). Todos exigen REPORTE_VER y aceptan `?formato=json|pdf|xlsx` (el PDF se abre en el navegador, el Excel se descarga).

| Ruta | CU |
|---|---|
| `GET /reportes/inventario` | CU-12 |
| `GET /reportes/disponibilidad` | CU-13 |
| `GET /reportes/por-cliente` · `GET /reportes/por-tecnico` | CU-14 |
| `GET /reportes/facturacion` | Lean Canvas (solo Administrador, aunque no tenga REPORTE_VER) |

## Auditoría (SS-05)

### `GET /auditoria?usuario=&tabla=&accion=&desde=&hasta=&pagina=` · AUDITORIA_VER · CU-18

```json
{
  "total": 1,
  "datos": [
    {
      "id_auditoria": 57, "fecha": "2026-09-20T17:00:00-05:00", "usuario": "Kevin Huerta",
      "accion": "UPDATE", "tabla": "asignaciones", "id_registro": 2, "ip": "192.168.1.34",
      "antes": { "fecha_devolucion": null }, "despues": { "fecha_devolucion": "2026-09-20T17:00:00-05:00", "id_estado_devolucion": 3 }
    }
  ]
}
```

Solo lectura: no hay POST, PATCH ni DELETE. Aunque alguien lo intentara, la BD lo rechaza.

## Salud

`GET /salud` → `{ "estado": "ok", "bd": "ok" }` (sin autenticación). Render usa `/actuator/health` para su chequeo de salud.
