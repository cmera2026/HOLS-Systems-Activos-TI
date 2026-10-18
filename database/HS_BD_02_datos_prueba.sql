-- =====================================================================
--  PROYECTO HS-2026-009 · HOLS SYSTEMS PERÚ
--  DISEÑO FÍSICO · Script 02: Datos de prueba
--  Ejecutar DESPUÉS de HS_BD_01_esquema.sql
--  Todos los datos son SIMULADOS (Charter 3.4: datos anonimizados).
--  Contraseña de todos los usuarios de prueba: Hols2026*
-- =====================================================================

BEGIN;

-- ---------------------------------------------------------------------
-- Catálogos
-- ---------------------------------------------------------------------
INSERT INTO planes (nombre, equipos_min, equipos_max, precio_por_equipo) VALUES
    ('BASICO',        1,   50, 1.00),
    ('PROFESIONAL',  51,  200, 0.80),
    ('EMPRESARIAL', 201, NULL, 0.50);

INSERT INTO estados_equipo (codigo, nombre) VALUES
    ('DISPONIBLE',    'Disponible'),
    ('ASIGNADO',      'Asignado'),
    ('EN_REPARACION', 'En reparación'),
    ('DESCARTADO',    'Descartado');

-- El tipo NO va en equipos: cada modelo tiene su tipo (equipos → modelos → tipos_equipo).
-- requiere_serie = FALSE solo para accesorios que normalmente no traen serie visible.
INSERT INTO tipos_equipo (nombre, categoria, requiere_serie) VALUES
    ('Laptop',             'COMPUTO',    TRUE),
    ('PC de escritorio',   'COMPUTO',    TRUE),
    ('Celular',            'MOVIL',      TRUE),
    ('Monitor',            'PERIFERICO', TRUE),
    ('Impresora',          'IMPRESION',  TRUE),
    ('All-in-one',         'COMPUTO',    TRUE),
    ('Tablet',             'MOVIL',      TRUE),
    ('Teclado',            'PERIFERICO', FALSE),
    ('Mouse',              'PERIFERICO', FALSE),
    ('Combo teclado/mouse','PERIFERICO', FALSE),
    ('Docking station',    'PERIFERICO', TRUE),
    ('Audífonos / headset','PERIFERICO', FALSE),
    ('Cámara web',         'PERIFERICO', FALSE),
    ('Escáner',            'IMPRESION',  TRUE),
    ('Proyector',          'OTRO',       TRUE),
    ('Router / switch',    'RED',        TRUE),
    ('UPS',                'OTRO',       TRUE);

INSERT INTO marcas (nombre) VALUES
    ('Dell'), ('HP'), ('Lenovo'), ('Samsung'), ('Epson'), ('Apple'), ('Logitech'), ('TP-Link');

INSERT INTO modelos (id_marca, id_tipo_equipo, nombre)
SELECT m.id_marca, t.id_tipo_equipo, x.modelo
FROM (VALUES
    (1, 'Dell',    'Laptop',           'Latitude 5440'),
    (2, 'HP',      'Laptop',           'ProBook 450 G10'),
    (3, 'Lenovo',  'Laptop',           'ThinkPad E14 Gen 5'),
    (4, 'Dell',    'PC de escritorio', 'OptiPlex 7010'),
    (5, 'HP',      'PC de escritorio', 'ProDesk 400 G9'),
    (6, 'Samsung', 'Celular',          'Galaxy A54'),
    (7, 'Apple',   'Celular',          'iPhone 13'),
    (8, 'Dell',    'Monitor',          'P2422H'),
    (9, 'Samsung', 'Monitor',          'S24C310'),
    (10, 'Epson',   'Impresora',        'EcoTank L3250'),
    (11, 'HP',      'Impresora',        'LaserJet M404dn'),
    (12, 'Logitech','Teclado',          'K120'),
    (13, 'Logitech','Mouse',            'M90'),
    (14, 'Logitech','Combo teclado/mouse','MK270'),
    (15, 'Dell',    'Docking station',  'WD19S'),
    (16, 'Logitech','Audífonos / headset','H390'),
    (17, 'Lenovo',  'Tablet',           'Tab M10'),
    (18, 'HP',      'All-in-one',       'ProOne 440 G9'),
    (19, 'TP-Link', 'Router / switch',  'TL-SG1016D')
) AS x(n, marca, tipo, modelo)
JOIN marcas m       ON m.nombre = x.marca
JOIN tipos_equipo t ON t.nombre = x.tipo
ORDER BY x.n;

INSERT INTO tipos_documento (codigo, nombre) VALUES
    ('ACTA_ENTREGA',    'Acta de entrega'),
    ('ACTA_DEVOLUCION', 'Acta de devolución'),
    ('FACTURA',         'Factura de compra'),
    ('GARANTIA',        'Certificado de garantía'),
    ('EVIDENCIA',       'Foto / evidencia'),
    ('OTRO',            'Otro documento');

-- ---------------------------------------------------------------------
-- Roles y permisos (actores del Plan de Requerimientos 6.2.2)
-- ---------------------------------------------------------------------
INSERT INTO roles (codigo, nombre, descripcion) VALUES
    ('ADMINISTRADOR', 'Administrador del Sistema', 'Gestiona usuarios, roles y permisos'),
    ('COORDINADOR',   'Coordinador de Activos',    'Registra equipos, asignaciones y documentos'),
    ('GERENTE',       'Gerente de Operaciones',    'Consulta inventario y genera reportes'),
    ('TECNICO',       'Técnico de Campo',          'Registra devoluciones y escanea QR'),
    ('AUDITOR',       'Auditor Interno',           'Consulta logs sin modificar datos');

INSERT INTO permisos (codigo, modulo, descripcion) VALUES
    ('EQUIPO_VER',        'SS-01', 'Buscar y ver ficha de equipos (CU-02, CU-03)'),
    ('EQUIPO_CREAR',      'SS-01', 'Registrar nuevo equipo (CU-01)'),
    ('EQUIPO_EDITAR',     'SS-01', 'Editar datos del equipo'),
    ('QR_GENERAR',        'SS-01', 'Generar e imprimir QR (CU-04)'),
    ('DOC_SUBIR',         'SS-01', 'Adjuntar documentos (CU-05)'),
    ('DOC_VER',           'SS-01', 'Consultar documentos (CU-06)'),
    ('ASIG_CREAR',        'SS-02', 'Registrar asignación (CU-07)'),
    ('ACTA_GENERAR',      'SS-02', 'Generar acta de entrega (CU-08)'),
    ('ASIG_DEVOLVER',     'SS-02', 'Registrar devolución (CU-09)'),
    ('EQUIPO_ESTADO',     'SS-02', 'Actualizar estado (CU-10)'),
    ('HISTORIAL_VER',     'SS-02', 'Consultar historial (CU-11)'),
    ('REPORTE_VER',       'SS-03', 'Reportes e indicadores (CU-12, CU-13, CU-14)'),
    ('CLIENTE_GESTIONAR', 'SS-04', 'Administrar empresas cliente y colaboradores'),
    ('USUARIO_GESTIONAR', 'SS-04', 'Gestionar usuarios y roles (CU-16)'),
    ('PERMISO_GESTIONAR', 'SS-04', 'Gestionar permisos (CU-17)'),
    ('AUDITORIA_VER',     'SS-05', 'Consultar logs de auditoría (CU-18)');

INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM (VALUES
    ('ADMINISTRADOR', 'USUARIO_GESTIONAR'), ('ADMINISTRADOR', 'PERMISO_GESTIONAR'),
    ('ADMINISTRADOR', 'CLIENTE_GESTIONAR'), ('ADMINISTRADOR', 'EQUIPO_VER'),
    ('COORDINADOR', 'EQUIPO_VER'),  ('COORDINADOR', 'EQUIPO_CREAR'), ('COORDINADOR', 'EQUIPO_EDITAR'),
    ('COORDINADOR', 'QR_GENERAR'),  ('COORDINADOR', 'DOC_SUBIR'),    ('COORDINADOR', 'DOC_VER'),
    ('COORDINADOR', 'ASIG_CREAR'),  ('COORDINADOR', 'ACTA_GENERAR'), ('COORDINADOR', 'EQUIPO_ESTADO'),
    ('COORDINADOR', 'HISTORIAL_VER'), ('COORDINADOR', 'REPORTE_VER'), ('COORDINADOR', 'CLIENTE_GESTIONAR'),
    ('GERENTE', 'EQUIPO_VER'), ('GERENTE', 'DOC_VER'), ('GERENTE', 'HISTORIAL_VER'), ('GERENTE', 'REPORTE_VER'),
    ('TECNICO', 'EQUIPO_VER'), ('TECNICO', 'DOC_SUBIR'), ('TECNICO', 'DOC_VER'),
    ('TECNICO', 'ASIG_DEVOLVER'), ('TECNICO', 'EQUIPO_ESTADO'), ('TECNICO', 'HISTORIAL_VER'),
    ('AUDITOR', 'AUDITORIA_VER')
) AS x(rol, permiso)
JOIN roles r    ON r.codigo = x.rol
JOIN permisos p ON p.codigo = x.permiso;

-- ---------------------------------------------------------------------
-- Tenants: HOLS + una segunda empresa de soporte para probar aislamiento
-- ---------------------------------------------------------------------
INSERT INTO empresas_soporte (id_plan, ruc, razon_social, email_contacto, telefono)
SELECT p.id_plan, x.ruc, x.razon, x.email, x.tel
FROM (VALUES
    (1, 'PROFESIONAL', '20600000001', 'HOLS SYSTEMS PERÚ S.A.C.', 'contacto@hols.test',   '014000001'),
    (2, 'BASICO',      '20600000002', 'Soporte Andino S.A.C.',    'contacto@andino.test', '014000002')
) AS x(n, plan, ruc, razon, email, tel)
JOIN planes p ON p.nombre = x.plan
ORDER BY x.n;

INSERT INTO empresas_cliente (id_empresa_soporte, ruc, razon_social, contacto_nombre, contacto_email, direccion)
SELECT s.id_empresa_soporte, x.ruc, x.razon, x.contacto, x.email, x.dir
FROM (VALUES
    (1, '20600000001', '20100000011', 'Distribuidora Norte S.A.C.',   'Rosa Quispe',   'rquispe@norte.test',   'Av. Industrial 123, Lima'),
    (2, '20600000001', '20100000012', 'Estudio Contable Delta E.I.R.L.', 'Luis Paredes', 'lparedes@delta.test', 'Jr. Cusco 456, Lima'),
    (3, '20600000001', '20100000013', 'Clínica Santa Elena S.A.',     'Ana Torres',    'atorres@selena.test',  'Av. Arequipa 789, Lima'),
    (4, '20600000002', '20100000021', 'Minera Cordillera S.A.',       'Jorge Huamán',  'jhuaman@cordi.test',   'Calle Real 10, Huancayo')
) AS x(n, ruc_soporte, ruc, razon, contacto, email, dir)
JOIN empresas_soporte s ON s.ruc = x.ruc_soporte
ORDER BY x.n;

INSERT INTO colaboradores (id_cliente, numero_documento, nombres, apellidos, cargo, area, email)
SELECT c.id_cliente, x.doc, x.nom, x.ape, x.cargo, x.area, x.email
FROM (VALUES
    (1, '20100000011', '70000001', 'María',  'Gonzales Ríos',  'Analista de ventas', 'Comercial',  'mgonzales@norte.test'),
    (2, '20100000011', '70000002', 'Pedro',  'Salazar Vega',   'Jefe de almacén',    'Logística',  'psalazar@norte.test'),
    (3, '20100000012', '70000003', 'Lucía',  'Fernández Soto', 'Contadora',          'Contabilidad','lfernandez@delta.test'),
    (4, '20100000013', '70000004', 'Diego',  'Ramos Castillo', 'Recepcionista',      'Admisión',   'dramos@selena.test'),
    (5, '20100000021', '70000005', 'Carmen', 'Rojas Mendoza',  'Ingeniera de minas', 'Operaciones','crojas@cordi.test')
) AS x(n, ruc_cliente, doc, nom, ape, cargo, area, email)
JOIN empresas_cliente c ON c.ruc = x.ruc_cliente
ORDER BY x.n;

-- ---------------------------------------------------------------------
-- Usuarios (hash bcrypt generado con pgcrypto)
-- ---------------------------------------------------------------------
INSERT INTO usuarios (id_empresa_soporte, id_rol, nombres, apellidos, email, password_hash)
SELECT s.id_empresa_soporte, r.id_rol, x.nom, x.ape, x.email, crypt('Hols2026*', gen_salt('bf', 10))
FROM (VALUES
    (1, '20600000001', 'ADMINISTRADOR', 'Christian', 'Ocampo',    'admin@hols.test'),
    (2, '20600000001', 'COORDINADOR',   'Sofía',     'Medina',    'coordinador@hols.test'),
    (3, '20600000001', 'GERENTE',       'Ricardo',   'Vargas',    'gerente@hols.test'),
    (4, '20600000001', 'TECNICO',       'Kevin',     'Huerta',    'tecnico1@hols.test'),
    (5, '20600000001', 'TECNICO',       'Andrea',    'Chávez',    'tecnico2@hols.test'),
    (6, '20600000001', 'AUDITOR',       'Patricia',  'León',      'auditor@hols.test'),
    (7, '20600000002', 'ADMINISTRADOR', 'Mario',     'Cáceres',   'admin@andino.test'),
    (8, '20600000002', 'TECNICO',       'Julio',     'Poma',      'tecnico@andino.test')
) AS x(n, ruc_soporte, rol, nom, ape, email)
JOIN empresas_soporte s ON s.ruc = x.ruc_soporte
JOIN roles r            ON r.codigo = x.rol
ORDER BY x.n;

-- A partir de aquí la auditoría registra al coordinador de HOLS como autor
SELECT set_config('app.id_usuario', (SELECT id_usuario FROM usuarios WHERE email = 'coordinador@hols.test')::text, true);
SELECT set_config('app.ip', '192.168.1.20', true);

-- ---------------------------------------------------------------------
-- Equipos (el trigger pone estado DISPONIBLE, código EQ-xxxxxx y QR)
-- ---------------------------------------------------------------------
INSERT INTO equipos (id_empresa_soporte, id_cliente_propietario, id_modelo, numero_serie,
                     especificaciones, fecha_compra, costo_compra, fecha_fin_garantia, id_usuario_registro)
SELECT s.id_empresa_soporte, c.id_cliente, m.id_modelo, x.serie, x.specs,
       x.fcompra::DATE, x.costo, x.fgarantia::DATE, u.id_usuario
FROM (VALUES
    (1, '20600000001', '20100000011', 'Latitude 5440',      'DL5440-0001', 'i5-1335U, 16GB RAM, 512GB SSD', '2025-03-10', 3899.90, '2028-03-10', 'coordinador@hols.test'),
    (2, '20600000001', '20100000011', 'ProBook 450 G10',    'HP450-0002',  'i7-1355U, 16GB RAM, 1TB SSD',   '2025-05-22', 4250.00, '2027-05-22', 'coordinador@hols.test'),
    (3, '20600000001', '20100000011', 'Galaxy A54',         'SMA54-0003',  '8GB RAM, 256GB',                '2025-07-01', 1399.00, '2026-07-01', 'coordinador@hols.test'),
    (4, '20600000001', '20100000012', 'ThinkPad E14 Gen 5', 'LNE14-0004',  'Ryzen 5 7530U, 16GB, 512GB',    '2024-11-15', 3500.00, '2027-11-15', 'coordinador@hols.test'),
    (5, '20600000001', '20100000012', 'P2422H',             'DLP24-0005',  '24" FHD IPS',                   '2024-11-15',  799.00, '2027-11-15', 'coordinador@hols.test'),
    (6, '20600000001', '20100000013', 'OptiPlex 7010',      'DLO70-0006',  'i5-13500, 16GB, 512GB',         '2025-01-20', 3100.00, '2028-01-20', 'coordinador@hols.test'),
    (7, '20600000001', '20100000013', 'EcoTank L3250',      'EPL32-0007',  'Multifuncional WiFi',           '2025-01-20',  749.00, '2026-01-20', 'coordinador@hols.test'),
    (8, '20600000001', NULL,          'ProDesk 400 G9',     'HPPD4-0008',  'i5-12500, 8GB, 256GB (stock)',  '2025-08-05', 2650.00, '2028-08-05', 'coordinador@hols.test'),
    (9, '20600000001', NULL,          'S24C310',            'SMS24-0009',  '24" FHD (stock)',               '2025-08-05',  489.00, '2027-08-05', 'coordinador@hols.test'),
    (10, '20600000001', NULL,          'iPhone 13',          'APIP13-0010', '128GB (stock)',                 '2024-02-14', 2899.00, '2025-02-14', 'coordinador@hols.test'),
    (11, '20600000002', '20100000021', 'Latitude 5440',      'DL5440-0001', 'i5, 16GB (misma serie que en HOLS: permitido, es otro tenant)', '2025-06-01', 3899.90, '2028-06-01', 'admin@andino.test'),
    (12, '20600000002', '20100000021', 'LaserJet M404dn',    'HPLJ4-0012',  'Láser monocromática',           '2025-06-01', 1250.00, '2027-06-01', 'admin@andino.test')
) AS x(n, ruc_soporte, ruc_cliente, modelo, serie, specs, fcompra, costo, fgarantia, email_usuario)
JOIN empresas_soporte s      ON s.ruc = x.ruc_soporte
LEFT JOIN empresas_cliente c ON c.ruc = x.ruc_cliente
JOIN modelos m               ON m.nombre = x.modelo
JOIN usuarios u              ON u.email = x.email_usuario
ORDER BY x.n;

-- ---------------------------------------------------------------------
-- Asignaciones (el trigger cambia el equipo a ASIGNADO y llena movimientos)
-- ---------------------------------------------------------------------
INSERT INTO asignaciones (id_equipo, id_cliente, id_colaborador, id_tecnico, id_usuario_registro,
                          fecha_asignacion, ubicacion, observaciones)
SELECT e.id_equipo, c.id_cliente, co.id_colaborador, t.id_usuario, r.id_usuario,
       x.fecha::TIMESTAMPTZ, x.ubic, x.obs
FROM (VALUES
    ('DL5440-0001', '20600000001', '20100000011', '70000001', 'tecnico1@hols.test', 'coordinador@hols.test', '2026-09-01 09:00-05', 'Sede central - 2do piso',  'Entrega por ingreso de personal'),
    ('SMA54-0003',  '20600000001', '20100000011', '70000002', 'tecnico1@hols.test', 'coordinador@hols.test', '2026-09-02 10:30-05', 'Almacén Callao',           'Celular corporativo'),
    ('LNE14-0004',  '20600000001', '20100000012', '70000003', 'tecnico2@hols.test', 'coordinador@hols.test', '2026-09-05 15:00-05', 'Oficina Jr. Cusco',        NULL),
    ('DLO70-0006',  '20600000001', '20100000013', '70000004', 'tecnico2@hols.test', 'coordinador@hols.test', '2026-09-08 08:00-05', 'Admisión - módulo 1',      NULL),
    ('HPPD4-0008',  '20600000001', '20100000013', NULL,       'tecnico2@hols.test', 'coordinador@hols.test', '2026-09-10 11:00-05', 'Sala de espera (kiosko)',  'Equipo de stock prestado a la clínica'),
    ('DL5440-0001', '20600000002', '20100000021', '70000005', 'tecnico@andino.test','admin@andino.test',     '2026-09-12 09:00-05', 'Campamento Huancayo',      NULL)
) AS x(serie, ruc_soporte, ruc_cliente, doc_colab, email_tec, email_reg, fecha, ubic, obs)
JOIN empresas_soporte s     ON s.ruc = x.ruc_soporte
JOIN equipos e              ON e.numero_serie = x.serie AND e.id_empresa_soporte = s.id_empresa_soporte
JOIN empresas_cliente c     ON c.ruc = x.ruc_cliente
LEFT JOIN colaboradores co  ON co.numero_documento = x.doc_colab
JOIN usuarios t             ON t.email = x.email_tec
JOIN usuarios r             ON r.email = x.email_reg
ORDER BY x.fecha;

-- Devolución (CU-09): el celular regresa malogrado → EN_REPARACION
SELECT set_config('app.id_usuario', (SELECT id_usuario FROM usuarios WHERE email = 'tecnico1@hols.test')::text, true);
UPDATE asignaciones a
SET fecha_devolucion         = '2026-09-20 17:00-05',
    id_estado_devolucion     = fn_id_estado('EN_REPARACION'),
    id_usuario_devolucion    = (SELECT id_usuario FROM usuarios WHERE email = 'tecnico1@hols.test'),
    observaciones_devolucion = 'Pantalla rota, se envía a servicio técnico'
FROM equipos e
WHERE e.id_equipo = a.id_equipo AND e.numero_serie = 'SMA54-0003' AND a.fecha_devolucion IS NULL;

-- Cambio manual de estado (CU-10): el iPhone sin garantía se da de baja
SELECT fn_cambiar_estado_equipo(
    (SELECT id_equipo FROM equipos WHERE numero_serie = 'APIP13-0010'),
    'DESCARTADO',
    (SELECT id_usuario FROM usuarios WHERE email = 'tecnico1@hols.test'),
    'Batería hinchada, fuera de garantía'
);

-- ---------------------------------------------------------------------
-- Documentos (rutas de Supabase Storage)
-- ---------------------------------------------------------------------
SELECT set_config('app.id_usuario', (SELECT id_usuario FROM usuarios WHERE email = 'coordinador@hols.test')::text, true);
INSERT INTO documentos (id_equipo, id_asignacion, id_tipo_documento, nombre_archivo, ruta_archivo,
                        tipo_mime, tamano_bytes, descripcion, id_usuario_subida)
SELECT e.id_equipo,
       CASE WHEN x.con_asig THEN (SELECT a.id_asignacion FROM asignaciones a
                                  WHERE a.id_equipo = e.id_equipo ORDER BY a.fecha_asignacion DESC LIMIT 1) END,
       td.id_tipo_documento, x.archivo,
       'tenant-' || e.id_empresa_soporte || '/equipos/' || e.id_equipo || '/' || x.archivo,
       x.mime, x.bytes, x.descr, u.id_usuario
FROM (VALUES
    (1, 'DL5440-0001', TRUE,  'ACTA_ENTREGA',    'acta_entrega_EQ1.pdf',  'application/pdf', 185000, 'Acta firmada por M. Gonzales'),
    (2, 'DL5440-0001', FALSE, 'FACTURA',         'factura_F001-1234.pdf', 'application/pdf', 240000, 'Factura de compra'),
    (3, 'DL5440-0001', FALSE, 'GARANTIA',        'garantia_dell.pdf',     'application/pdf', 120000, 'Garantía 3 años'),
    (4, 'SMA54-0003',  TRUE,  'ACTA_DEVOLUCION', 'acta_devolucion_EQ3.pdf','application/pdf', 150000, 'Devolución con pantalla rota'),
    (5, 'SMA54-0003',  TRUE,  'EVIDENCIA',       'foto_pantalla.jpg',     'image/jpeg',      950000, 'Foto del daño'),
    (6, 'LNE14-0004',  TRUE,  'ACTA_ENTREGA',    'acta_entrega_EQ4.pdf',  'application/pdf', 178000, NULL)
) AS x(n, serie, con_asig, tipo, archivo, mime, bytes, descr)
JOIN equipos e          ON e.numero_serie = x.serie AND e.id_empresa_soporte = (SELECT id_empresa_soporte FROM empresas_soporte WHERE ruc = '20600000001')
JOIN tipos_documento td ON td.codigo = x.tipo
JOIN usuarios u         ON u.email = 'coordinador@hols.test'
ORDER BY x.n;

COMMIT;

-- FIN DEL SCRIPT 02
