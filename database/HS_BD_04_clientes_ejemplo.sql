-- =====================================================================
--  PROYECTO HS-2026-009 · HOLS SYSTEMS PERÚ
--  Script 04: más clientes de ejemplo para las pruebas y la demo
--  Ejecutar DESPUÉS de los scripts 01 y 02. Se puede correr varias veces:
--  lo que ya existe no se duplica.
--  Todos los datos son SIMULADOS (RUC, DNI, correos y teléfonos inventados).
-- =====================================================================

BEGIN;

-- La auditoría registra estas filas a nombre de la coordinadora
SELECT set_config('app.id_usuario', (SELECT id_usuario FROM usuarios WHERE email = 'coordinador@hols.test')::text, true);

-- ---------------------------------------------------------------------
-- Empresas cliente de HOLS
-- ---------------------------------------------------------------------
INSERT INTO empresas_cliente (id_empresa_soporte, ruc, razon_social, contacto_nombre, contacto_email, telefono, direccion)
SELECT s.id_empresa_soporte, x.ruc, x.razon, x.contacto, x.email, x.telefono, x.direccion
FROM (VALUES
    ('20605123451', 'Yaku Travel S.A.C.',                 'Rosa Quispe Mamani',   'operaciones@yakutravel.test', '014510001', 'Av. Larco 345, Miraflores'),
    ('20605123452', 'Inka Express Logística S.A.C.',      'Jorge Huamán Ríos',    'sistemas@inkaexpress.test',   '014510002', 'Av. Argentina 1200, Callao'),
    ('20605123453', 'Café Andino Tostadores E.I.R.L.',    'Lucía Paredes Soto',   'admin@cafeandino.test',       '014510003', 'Jr. Ucayali 220, Cercado de Lima'),
    ('20605123454', 'Colegio Santa Rosa de Lima S.A.C.',  'Miguel Torres Vega',   'ti@colegiosantarosa.test',    '014510004', 'Av. Brasil 900, Jesús María'),
    ('20605123455', 'Constructora Pacífico Sur S.A.',     'Carmen Rojas Álvarez', 'logistica@pacificosur.test',  '014510005', 'Av. Javier Prado Este 4500, Santiago de Surco')
) AS x(ruc, razon, contacto, email, telefono, direccion)
CROSS JOIN empresas_soporte s
WHERE s.ruc = '20600000001'
ON CONFLICT (id_empresa_soporte, ruc) DO NOTHING;

-- ---------------------------------------------------------------------
-- Colaboradores
-- ---------------------------------------------------------------------
INSERT INTO colaboradores (id_cliente, numero_documento, nombres, apellidos, cargo, area, email)
SELECT c.id_cliente, x.doc, x.nombres, x.apellidos, x.cargo, x.area, x.email
FROM (VALUES
    ('20605123451', '71000001', 'Valeria',  'Condori Huanca',  'Asesora de viajes',      'Ventas',       'vcondori@yakutravel.test'),
    ('20605123451', '71000002', 'Diego',    'Salas Ccori',     'Jefe de operaciones',    'Operaciones',  'dsalas@yakutravel.test'),
    ('20605123451', '71000003', 'Andrea',   'Flores Inga',     'Guía de turismo',        'Operaciones',  NULL),
    ('20605123452', '71000004', 'Ricardo',  'Mendoza Palacios','Supervisor de almacén',  'Almacén',      'rmendoza@inkaexpress.test'),
    ('20605123452', '71000005', 'Silvia',   'Chumpitaz Reyes', 'Analista de despacho',   'Despacho',     'schumpitaz@inkaexpress.test'),
    ('20605123453', '71000006', 'Martín',   'Ccahuana Ruiz',   'Jefe de planta',         'Producción',   'mccahuana@cafeandino.test'),
    ('20605123453', '71000007', 'Paola',    'Gutiérrez Luna',  'Contadora',              'Finanzas',     'pgutierrez@cafeandino.test'),
    ('20605123454', '71000008', 'Hugo',     'Villanueva Cruz', 'Coordinador académico',  'Dirección',    'hvillanueva@colegiosantarosa.test'),
    ('20605123454', '71000009', 'Elena',    'Ramos Quispe',    'Docente de cómputo',     'Secundaria',   'eramos@colegiosantarosa.test'),
    ('20605123455', '71000010', 'Fernando', 'Castro Núñez',    'Residente de obra',      'Proyectos',    'fcastro@pacificosur.test'),
    ('20605123455', '71000011', 'Gabriela', 'Huertas Medina',  'Asistente de logística', 'Logística',    'ghuertas@pacificosur.test')
) AS x(ruc, doc, nombres, apellidos, cargo, area, email)
JOIN empresas_cliente c ON c.ruc = x.ruc
ON CONFLICT (id_cliente, numero_documento) DO NOTHING;

-- ---------------------------------------------------------------------
-- Equipos nuevos (el código EQ-xxxxxx y el QR los genera la BD)
-- ---------------------------------------------------------------------
INSERT INTO equipos (id_empresa_soporte, id_cliente_propietario, id_modelo, numero_serie, especificaciones,
                     fecha_compra, costo_compra, fecha_fin_garantia, id_usuario_registro)
SELECT s.id_empresa_soporte, c.id_cliente, mo.id_modelo, x.serie, x.specs,
       x.compra::date, x.costo, x.garantia::date, u.id_usuario
FROM (VALUES
    ('20605123451', 'Latitude 5440',      'YT-DL5440-0001', 'i5-1335U, 16 GB RAM, 512 GB SSD', '2026-03-02', 3899.90, '2029-03-02'),
    ('20605123451', 'Galaxy A54',         'YT-SMA54-0002',  '8 GB RAM, 256 GB',                '2026-03-02', 1399.00, '2027-03-02'),
    ('20605123451', 'P2422H',             'YT-DLP24-0003',  '24" FHD IPS',                     '2026-03-02',  799.00, '2029-03-02'),
    ('20605123452', 'ThinkPad E14 Gen 5', 'IE-LNE14-0001',  'Ryzen 5 7530U, 16 GB, 512 GB',    '2025-11-20', 3500.00, '2028-11-20'),
    ('20605123452', 'LaserJet M404dn',    'IE-HPM40-0002',  'Láser monocromática, red',        '2025-11-20', 1290.00, '2026-11-20'),
    ('20605123453', 'ProOne 440 G9',      'CA-HPPO4-0001',  'i5-12500T, 16 GB, 512 GB',        '2026-01-15', 3650.00, '2029-01-15'),
    ('20605123454', 'Tab M10',            'CS-LNTM1-0001',  '4 GB RAM, 64 GB',                 '2026-02-10',  749.00, '2027-02-10'),
    ('20605123454', 'Tab M10',            'CS-LNTM1-0002',  '4 GB RAM, 64 GB',                 '2026-02-10',  749.00, '2027-02-10'),
    ('20605123455', 'iPhone 13',          'PS-APIP1-0001',  '128 GB',                          '2025-09-01', 2899.00, '2026-09-01')
) AS x(ruc, modelo, serie, specs, compra, costo, garantia)
JOIN empresas_cliente c ON c.ruc = x.ruc
JOIN modelos mo         ON mo.nombre = x.modelo
CROSS JOIN empresas_soporte s
JOIN usuarios u         ON u.email = 'coordinador@hols.test'
WHERE s.ruc = '20600000001'
ON CONFLICT (id_empresa_soporte, numero_serie) DO NOTHING;

-- ---------------------------------------------------------------------
-- Entregas: el trigger pasa cada equipo a ASIGNADO y escribe el historial.
-- Solo se asignan si siguen disponibles (por si el script se corre otra vez).
-- ---------------------------------------------------------------------
INSERT INTO asignaciones (id_equipo, id_cliente, id_colaborador, id_tecnico, id_usuario_registro,
                          fecha_asignacion, ubicacion, observaciones)
SELECT e.id_equipo, c.id_cliente, co.id_colaborador, t.id_usuario, u.id_usuario,
       x.fecha::timestamptz, x.ubicacion, x.obs
FROM (VALUES
    ('YT-DL5440-0001', '20605123451', '71000001', 'tecnico1@hols.test', '2026-03-05 09:30-05', 'Oficina Miraflores · counter 2', 'Laptop para ventas'),
    ('YT-SMA54-0002',  '20605123451', '71000002', 'tecnico1@hols.test', '2026-03-05 10:00-05', 'Oficina Miraflores',             'Celular de guardia de operaciones'),
    ('IE-LNE14-0001',  '20605123452', '71000004', 'tecnico2@hols.test', '2025-11-25 08:00-05', 'Almacén Callao · oficina',       NULL),
    ('CA-HPPO4-0001',  '20605123453', '71000006', 'tecnico2@hols.test', '2026-01-20 11:00-05', 'Planta de tostado',              'Equipo para control de producción'),
    ('CS-LNTM1-0001',  '20605123454', '71000009', 'tecnico1@hols.test', '2026-02-12 14:00-05', 'Laboratorio de cómputo',         'Tablet para clases')
) AS x(serie, ruc, doc, tecnico, fecha, ubicacion, obs)
JOIN equipos e           ON e.numero_serie = x.serie
JOIN empresas_cliente c  ON c.ruc = x.ruc
JOIN colaboradores co    ON co.id_cliente = c.id_cliente AND co.numero_documento = x.doc
JOIN usuarios t          ON t.email = x.tecnico
JOIN usuarios u          ON u.email = 'coordinador@hols.test'
WHERE e.id_estado = fn_id_estado('DISPONIBLE')
  AND NOT EXISTS (SELECT 1 FROM asignaciones a WHERE a.id_equipo = e.id_equipo AND a.fecha_devolucion IS NULL);

COMMIT;

-- FIN DEL SCRIPT 04
