# Reportes clave

Todos los reportes salen de **vistas** de la BD. No se guardan en tablas, así que siempre están al día (OBN-05). Todos aceptan `?formato=json|pdf|xlsx` y exigen el permiso REPORTE_VER. Tiempo objetivo: menos de 10 segundos (RNF-E03).

## 1. Inventario general · `GET /reportes/inventario` · CU-12

- **Filtros:** `cliente`, `tipo`, `categoria`, `estado`, `desde`, `hasta` (fecha de registro).
- **Fuente:** `v_inventario_equipos`.
- **Columnas:** código, serie, tipo, categoría, marca, modelo, estado, cliente propietario, cliente asignado, colaborador, técnico, ubicación, fecha de asignación, garantía vigente.
- **Totales al pie:** cantidad por estado.

## 2. Disponibilidad · `GET /reportes/disponibilidad` · CU-13

- **Fuente:** `v_disponibilidad`.
- **Muestra:** cantidad de equipos por estado. Alimenta las tarjetas del panel principal.

```sql
SELECT estado, cantidad FROM v_disponibilidad WHERE id_empresa_soporte = $1;
```

## 3. Por cliente · `GET /reportes/por-cliente` · CU-14

- **Muestra:** para cada cliente, el total de equipos y cuántos están asignados, disponibles, en reparación y descartados (gráfico de barras apiladas en la pantalla 08).

```sql
SELECT COALESCE(cliente_propietario, 'Stock propio') AS cliente,
       COUNT(*) AS total,
       COUNT(*) FILTER (WHERE estado = 'ASIGNADO')      AS asignados,
       COUNT(*) FILTER (WHERE estado = 'DISPONIBLE')    AS disponibles,
       COUNT(*) FILTER (WHERE estado = 'EN_REPARACION') AS en_reparacion,
       COUNT(*) FILTER (WHERE estado = 'DESCARTADO')    AS descartados
FROM v_inventario_equipos
WHERE id_empresa_soporte = $1
GROUP BY 1 ORDER BY 1;
```

## 4. Por técnico · `GET /reportes/por-tecnico` · CU-14

- **Muestra:** las entregas y devoluciones de cada técnico en un rango de fechas.

```sql
SELECT u.nombres || ' ' || u.apellidos AS tecnico, e.codigo_activo, mo.nombre AS modelo,
       c.razon_social AS cliente, a.fecha_asignacion, a.fecha_devolucion, ed.codigo AS condicion_devolucion
FROM asignaciones a
JOIN usuarios u         ON u.id_usuario = a.id_tecnico
JOIN equipos e          ON e.id_equipo = a.id_equipo
JOIN modelos mo         ON mo.id_modelo = e.id_modelo
JOIN empresas_cliente c ON c.id_cliente = a.id_cliente
LEFT JOIN estados_equipo ed ON ed.id_estado = a.id_estado_devolucion
WHERE e.id_empresa_soporte = $1 AND a.fecha_asignacion BETWEEN $2 AND $3
ORDER BY tecnico, a.fecha_asignacion;
```

## 5. Acta de entrega (PDF) · `GET /asignaciones/:id/acta.pdf` · CU-08

- **Tamaño:** A4 vertical.
- **Encabezado:** razón social y RUC de la empresa de soporte, número del acta (`AE-AAAA-NNNN`) y fecha.
- **Contenido:** tabla de cliente, colaborador, ubicación y técnico; tabla del equipo (código, modelo, serie, especificaciones); condiciones de uso; observaciones; QR del equipo; firmas de quien entrega y quien recibe.
- **Formato:** el de la pantalla 07 del prototipo.

## 6. Cobro mensual estimado · `GET /reportes/facturacion` · solo Administrador

- **Fuente:** `v_facturacion_estimada`.
- **Cálculo:** equipos facturables (sin descartados) × precio por equipo del plan contratado.

## Exportación

| Formato | Cómo |
|---|---|
| JSON | Para mostrar en pantalla |
| PDF | Plantilla HTML convertida a PDF en el backend. Encabezado con la empresa, los filtros usados y la fecha y hora de generación |
| Excel (`.xlsx`) | Una hoja con los datos y una fila de totales. Los filtros usados van en las primeras filas |
