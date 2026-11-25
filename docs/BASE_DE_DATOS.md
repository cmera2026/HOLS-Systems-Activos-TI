# Base de datos

PostgreSQL 18 en Render (16 o superior en local). El diseño completo (plantilla lógica, normalización, diccionario de datos y pruebas) está en `HS_BD_Diseno_Logico_Fisico.docx`. Aquí va lo que un desarrollador necesita saber para programar contra la BD.

## Tablas (18)

| Bloque | Tablas |
|---|---|
| Multi-tenant | `planes`, `empresas_soporte` (tenant), `empresas_cliente`, `colaboradores` |
| Seguridad | `roles`, `permisos`, `rol_permiso` (N:M), `usuarios` |
| Catálogos | `tipos_equipo`, `marcas`, `modelos`, `estados_equipo`, `tipos_documento` |
| Núcleo | `equipos`, `asignaciones`, `documentos` |
| Historial | `movimientos`, `auditoria` |

```mermaid
erDiagram
    empresas_soporte ||--o{ empresas_cliente : atiende
    empresas_soporte ||--o{ usuarios : tiene
    empresas_soporte ||--o{ equipos : administra
    empresas_cliente ||--o{ colaboradores : emplea
    empresas_cliente |o--o{ equipos : "es propietario"
    modelos ||--o{ equipos : "modelo de"
    equipos ||--o{ asignaciones : "se asigna en"
    empresas_cliente ||--o{ asignaciones : recibe
    colaboradores |o--o{ asignaciones : recibe
    equipos ||--o{ documentos : tiene
    asignaciones |o--o{ documentos : "acta de"
    equipos ||--o{ movimientos : historial
    usuarios ||--o{ auditoria : realiza
```

## Lo que la BD hace sola (no programarlo dos veces)

| Qué | Cómo | Qué debe hacer el backend |
|---|---|---|
| Estado inicial `DISPONIBLE` | trigger `fn_equipos_before` | No enviar `id_estado` al crear |
| Código de activo `EQ-000001` | trigger `fn_equipos_before` | No enviar `codigo_activo` |
| UUID del QR | `DEFAULT gen_random_uuid()` | Leerlo con `RETURNING codigo_qr` |
| Serie única por tenant | `UNIQUE (id_empresa_soporte, numero_serie)` | Capturar el error `23505` y responder 409 |
| Serie obligatoria según el tipo | trigger `fn_equipos_before` + `tipos_equipo.requiere_serie` | Mostrar el mensaje; en el formulario, marcar la serie como opcional solo si el tipo no la pide |
| Solo asignar equipos disponibles | trigger `fn_asignaciones_before` | Capturar el error `P0001` y mostrar el mensaje |
| Una sola asignación abierta | índice único parcial `uq_asignacion_activa` | Igual que arriba |
| Equipo pasa a `ASIGNADO` / estado de devolución | trigger `fn_asignaciones_after` | Nada: solo insertar o actualizar la asignación |
| Historial | triggers → tabla `movimientos` | Solo leerla |
| Auditoría | trigger `fn_auditar` | Hacer `set_config('app.id_usuario', …)` en cada transacción |
| Historial y auditoría inmutables | trigger `fn_bloquear_cambios` | Nunca hacer UPDATE ni DELETE en esas tablas |
| Contraseña cifrada | `CHECK (password_hash ~ '^\$2[aby]\$')` | Guardar el hash bcrypt, nunca el texto |

## Tipo de equipo

El tipo **no** está en `equipos`: sale del modelo (`equipos → modelos → tipos_equipo`). Un Latitude 5440 siempre es una laptop, así que guardar el tipo también en el equipo sería repetir datos (rompe la 3FN) y abriría la puerta a incoherencias.

- `tipos_equipo.categoria`: `COMPUTO`, `MOVIL`, `PERIFERICO`, `IMPRESION`, `RED` u `OTRO`. Sirve para agrupar reportes.
- `tipos_equipo.requiere_serie`: si es `FALSE` (teclado, mouse, combo, audífonos, cámara web), el equipo se puede registrar sin serie y se identifica por su código EQ y su QR. Varios equipos sin serie no chocan con el `UNIQUE`, porque en PostgreSQL los `NULL` no se consideran repetidos.
- Tipos cargados en los datos de prueba: Laptop, PC de escritorio, All-in-one, Celular, Tablet, Monitor, Teclado, Mouse, Combo teclado/mouse, Docking station, Audífonos / headset, Cámara web, Impresora, Escáner, Proyector, Router / switch y UPS. Para agregar uno nuevo basta un `INSERT` en `tipos_equipo`; no hay que tocar el código.

En el formulario **Registrar equipo**, el usuario elige primero el tipo y luego el modelo filtrado por ese tipo (`GET /catalogos/modelos?tipo=`). Lo que se guarda es solo `id_modelo`.

## Operaciones típicas

**Crear equipo (CU-01)**

```sql
INSERT INTO equipos (id_empresa_soporte, id_cliente_propietario, id_modelo, numero_serie,
                     especificaciones, fecha_compra, costo_compra, fecha_fin_garantia, id_usuario_registro)
VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9)
RETURNING id_equipo, codigo_activo, codigo_qr;
```

**Buscar equipos (CU-02)**: el índice trigram hace rápida la búsqueda parcial.

```sql
SELECT * FROM v_inventario_equipos
WHERE id_empresa_soporte = $1
  AND ($2::text IS NULL OR numero_serie ILIKE '%' || $2 || '%' OR codigo_activo ILIKE '%' || $2 || '%')
  AND ($3::text IS NULL OR estado = $3)
ORDER BY codigo_activo
LIMIT 50 OFFSET $4;
```

**Asignar (CU-07)**

```sql
INSERT INTO asignaciones (id_equipo, id_cliente, id_colaborador, id_tecnico, id_usuario_registro, fecha_asignacion, ubicacion, observaciones)
VALUES ($1, $2, $3, $4, $5, $6, $7, $8)
RETURNING id_asignacion;
```

**Devolver (CU-09)**

```sql
UPDATE asignaciones
SET fecha_devolucion = now(),
    id_estado_devolucion = fn_id_estado($2),      -- 'DISPONIBLE' | 'EN_REPARACION' | 'DESCARTADO'
    id_usuario_devolucion = $3,
    observaciones_devolucion = $4
WHERE id_asignacion = $1 AND fecha_devolucion IS NULL;
```

**Cambio manual de estado (CU-10)**: siempre con la función, nunca con UPDATE directo.

```sql
SELECT fn_cambiar_estado_equipo($1, 'EN_REPARACION', $2, 'Teclado dañado');
```

**Historial (CU-11)**

```sql
SELECT m.fecha, m.tipo_movimiento, ea.codigo AS estado_anterior, en.codigo AS estado_nuevo,
       u.nombres || ' ' || u.apellidos AS usuario, m.observacion
FROM movimientos m
JOIN estados_equipo en ON en.id_estado = m.id_estado_nuevo
LEFT JOIN estados_equipo ea ON ea.id_estado = m.id_estado_anterior
JOIN usuarios u ON u.id_usuario = m.id_usuario
WHERE m.id_equipo = $1
ORDER BY m.fecha DESC;
```

## Vistas

| Vista | Uso |
|---|---|
| `v_inventario_equipos` | Listado, búsqueda, ficha del QR, reporte de inventario |
| `v_disponibilidad` | Tarjetas del panel y reporte de disponibilidad |
| `v_facturacion_estimada` | Cobro mensual según el plan (Lean Canvas) |

## Errores de PostgreSQL que la API debe traducir

| Código | Significa | HTTP | Mensaje al usuario (ejemplo) |
|---|---|---|---|
| `23505` | UNIQUE violado | 409 | "Esa serie ya está registrada." |
| `23503` | FK violada | 409 / 422 | "El cliente o colaborador no existe o no pertenece a tu empresa." |
| `23514` | CHECK violado | 422 | "El archivo debe ser PDF, JPG o PNG de hasta 10 MB." |
| `P0001` | `RAISE EXCEPTION` de un trigger | 422 | Se muestra el mensaje del trigger tal cual (ya está en español) |
