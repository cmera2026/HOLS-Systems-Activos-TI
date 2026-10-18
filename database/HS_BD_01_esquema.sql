-- =====================================================================
--  PROYECTO HS-2026-009 · HOLS SYSTEMS PERÚ
--  Sistema Web de Gestión y Control de Activos TI Multicliente
--  DISEÑO FÍSICO · Script 01: Esquema (PostgreSQL 16 / Supabase)
--  Curso Integrador I: Sistemas - Software · UTP · Setiembre 2026
-- ---------------------------------------------------------------------
--  Orden del script:
--    0. Extensiones
--    1. Limpieza (para poder correrlo varias veces)
--    2. Tablas (catálogos → multi-tenant → seguridad → núcleo → historial)
--    3. Índices
--    4. Funciones y triggers (reglas de negocio RRN-01 … RRN-10)
--    5. Vistas para reportes
--    6. Row Level Security (opcional, comentado)
--
--  Multi-tenant de 2 niveles:
--    empresas_soporte (tenant, ej. HOLS) → empresas_cliente → colaboradores
-- =====================================================================


-- =====================================================================
-- 0. EXTENSIONES
-- =====================================================================
CREATE EXTENSION IF NOT EXISTS pgcrypto;   -- gen_random_uuid() y crypt() (bcrypt)
CREATE EXTENSION IF NOT EXISTS pg_trgm;    -- búsquedas parciales rápidas (ILIKE '%...%')


-- =====================================================================
-- 1. LIMPIEZA
-- =====================================================================
DROP VIEW IF EXISTS v_facturacion_estimada, v_disponibilidad, v_inventario_equipos CASCADE;

DROP TABLE IF EXISTS
    auditoria, movimientos, documentos, asignaciones, equipos,
    tipos_documento, estados_equipo, modelos, marcas, tipos_equipo,
    usuarios, rol_permiso, permisos, roles,
    colaboradores, empresas_cliente, empresas_soporte, planes
CASCADE;

DROP FUNCTION IF EXISTS
    fn_set_updated_at(), fn_id_estado(VARCHAR), fn_equipos_before(), fn_equipos_after_insert(),
    fn_asignaciones_before(), fn_asignaciones_after(), fn_bloquear_cambios(),
    fn_auditar(), fn_cambiar_estado_equipo(INTEGER, VARCHAR, INTEGER, TEXT)
CASCADE;


-- =====================================================================
-- 2. TABLAS
-- =====================================================================

-- ---------------------------------------------------------------------
-- 2.1 PLANES (modelo SaaS del Lean Canvas)
-- ---------------------------------------------------------------------
CREATE TABLE planes (
    id_plan            SMALLINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre             VARCHAR(30)   NOT NULL UNIQUE,
    equipos_min        INTEGER       NOT NULL CHECK (equipos_min >= 1),
    equipos_max        INTEGER       NULL,                      -- NULL = sin límite (201+)
    precio_por_equipo  NUMERIC(6,2)  NOT NULL CHECK (precio_por_equipo > 0),  -- S/ por equipo al mes
    activo             BOOLEAN       NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_planes_rango CHECK (equipos_max IS NULL OR equipos_max >= equipos_min)
);
COMMENT ON TABLE planes IS 'Planes de suscripción mensual según cantidad de equipos (Lean Canvas).';

-- ---------------------------------------------------------------------
-- 2.2 EMPRESAS_SOPORTE (TENANT: la empresa que paga, ej. HOLS SYSTEMS)
-- ---------------------------------------------------------------------
CREATE TABLE empresas_soporte (
    id_empresa_soporte INTEGER       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_plan            SMALLINT      NOT NULL REFERENCES planes(id_plan) ON DELETE RESTRICT,
    ruc                CHAR(11)      NOT NULL UNIQUE CHECK (ruc ~ '^[0-9]{11}$'),
    razon_social       VARCHAR(150)  NOT NULL,
    email_contacto     VARCHAR(150)  NOT NULL CHECK (email_contacto ~* '^[^@\s]+@[^@\s]+\.[^@\s]+$'),
    telefono           VARCHAR(20),
    activo             BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ   NOT NULL DEFAULT now()
);
COMMENT ON TABLE empresas_soporte IS 'Tenant. Empresa de soporte TI que usa la plataforma y paga la suscripción.';

-- ---------------------------------------------------------------------
-- 2.3 EMPRESAS_CLIENTE (empresas atendidas por cada empresa de soporte)
-- ---------------------------------------------------------------------
CREATE TABLE empresas_cliente (
    id_cliente         INTEGER       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa_soporte INTEGER       NOT NULL REFERENCES empresas_soporte(id_empresa_soporte) ON DELETE RESTRICT,
    ruc                CHAR(11)      NOT NULL CHECK (ruc ~ '^[0-9]{11}$'),
    razon_social       VARCHAR(150)  NOT NULL,
    contacto_nombre    VARCHAR(120),
    contacto_email     VARCHAR(150)  CHECK (contacto_email ~* '^[^@\s]+@[^@\s]+\.[^@\s]+$'),
    telefono           VARCHAR(20),
    direccion          VARCHAR(200),
    activo             BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    -- un mismo RUC no se repite dentro de la misma empresa de soporte
    CONSTRAINT uq_cliente_ruc_por_tenant UNIQUE (id_empresa_soporte, ruc),
    -- necesario para las FK compuestas que validan el tenant
    CONSTRAINT uq_cliente_tenant UNIQUE (id_cliente, id_empresa_soporte)
);
COMMENT ON TABLE empresas_cliente IS 'Empresas a las que la empresa de soporte presta servicio (ej. clientes de HOLS).';

-- ---------------------------------------------------------------------
-- 2.4 COLABORADORES (personas de la empresa cliente que reciben equipos)
-- ---------------------------------------------------------------------
CREATE TABLE colaboradores (
    id_colaborador     INTEGER       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_cliente         INTEGER       NOT NULL REFERENCES empresas_cliente(id_cliente) ON DELETE CASCADE,
    numero_documento   VARCHAR(15)   NOT NULL,                  -- DNI / CE
    nombres            VARCHAR(80)   NOT NULL,
    apellidos          VARCHAR(80)   NOT NULL,
    cargo              VARCHAR(80),
    area               VARCHAR(80),
    email              VARCHAR(150)  CHECK (email ~* '^[^@\s]+@[^@\s]+\.[^@\s]+$'),
    activo             BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_colaborador_doc UNIQUE (id_cliente, numero_documento),
    CONSTRAINT uq_colaborador_cliente UNIQUE (id_colaborador, id_cliente)
);
COMMENT ON TABLE colaboradores IS 'Trabajadores de las empresas cliente a quienes se les asigna un equipo.';

-- ---------------------------------------------------------------------
-- 2.5 ROLES, PERMISOS y ROL_PERMISO (N:M)  → CU-15, CU-16, CU-17
-- ---------------------------------------------------------------------
CREATE TABLE roles (
    id_rol             SMALLINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo             VARCHAR(20)   NOT NULL UNIQUE,           -- ADMINISTRADOR, COORDINADOR, ...
    nombre             VARCHAR(60)   NOT NULL,
    descripcion        VARCHAR(200)
);

CREATE TABLE permisos (
    id_permiso         SMALLINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo             VARCHAR(40)   NOT NULL UNIQUE,           -- EQUIPO_CREAR, ASIG_CREAR, ...
    modulo             VARCHAR(10)   NOT NULL CHECK (modulo IN ('SS-01','SS-02','SS-03','SS-04','SS-05')),
    descripcion        VARCHAR(150)  NOT NULL
);

CREATE TABLE rol_permiso (
    id_rol             SMALLINT      NOT NULL REFERENCES roles(id_rol)       ON DELETE CASCADE,
    id_permiso         SMALLINT      NOT NULL REFERENCES permisos(id_permiso) ON DELETE CASCADE,
    PRIMARY KEY (id_rol, id_permiso)
);
COMMENT ON TABLE rol_permiso IS 'Tabla intermedia N:M entre roles y permisos.';

-- ---------------------------------------------------------------------
-- 2.6 USUARIOS (personal de la empresa de soporte que entra al sistema)
-- ---------------------------------------------------------------------
CREATE TABLE usuarios (
    id_usuario         INTEGER       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa_soporte INTEGER       NOT NULL REFERENCES empresas_soporte(id_empresa_soporte) ON DELETE RESTRICT,
    id_rol             SMALLINT      NOT NULL REFERENCES roles(id_rol) ON DELETE RESTRICT,
    nombres            VARCHAR(80)   NOT NULL,
    apellidos          VARCHAR(80)   NOT NULL,
    email              VARCHAR(150)  NOT NULL CHECK (email ~* '^[^@\s]+@[^@\s]+\.[^@\s]+$'),
    password_hash      VARCHAR(255)  NOT NULL,                  -- bcrypt, NUNCA texto plano (RNF-S03)
    activo             BOOLEAN       NOT NULL DEFAULT TRUE,
    ultimo_acceso      TIMESTAMPTZ,
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_usuarios_hash CHECK (password_hash ~ '^\$2[aby]\$'),   -- obliga a que sea un hash bcrypt
    CONSTRAINT uq_usuario_tenant UNIQUE (id_usuario, id_empresa_soporte)
);
COMMENT ON TABLE usuarios IS 'Usuarios del sistema (coordinador, gerente, técnico, admin, auditor).';

-- ---------------------------------------------------------------------
-- 2.7 CATÁLOGOS DE EQUIPOS
-- ---------------------------------------------------------------------
CREATE TABLE tipos_equipo (
    id_tipo_equipo     SMALLINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre             VARCHAR(50)   NOT NULL UNIQUE,          -- Laptop, PC de escritorio, Celular, Monitor, Teclado, Mouse...
    categoria          VARCHAR(20)   NOT NULL
                       CHECK (categoria IN ('COMPUTO','MOVIL','PERIFERICO','IMPRESION','RED','OTRO')),
    requiere_serie     BOOLEAN       NOT NULL DEFAULT TRUE     -- FALSE = accesorios sin serie visible (teclado, mouse)
);
COMMENT ON TABLE tipos_equipo IS 'Catálogo de tipos de equipo. El equipo llega a su tipo por su modelo: equipos → modelos → tipos_equipo (3FN).';
COMMENT ON COLUMN tipos_equipo.requiere_serie IS 'Si es TRUE, el equipo debe tener número de serie. Si es FALSE, basta con el código EQ-000001 y su QR.';

CREATE TABLE marcas (
    id_marca           SMALLINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre             VARCHAR(50)   NOT NULL UNIQUE
);

CREATE TABLE modelos (
    id_modelo          INTEGER       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_marca           SMALLINT      NOT NULL REFERENCES marcas(id_marca)             ON DELETE RESTRICT,
    id_tipo_equipo     SMALLINT      NOT NULL REFERENCES tipos_equipo(id_tipo_equipo) ON DELETE RESTRICT,
    nombre             VARCHAR(80)   NOT NULL,
    CONSTRAINT uq_modelo_marca UNIQUE (id_marca, nombre)
);
COMMENT ON TABLE modelos IS 'Cada modelo pertenece a una marca y a un tipo de equipo (evita repetir marca/tipo en equipos → 3FN).';

CREATE TABLE estados_equipo (
    id_estado          SMALLINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo             VARCHAR(20)   NOT NULL UNIQUE CHECK (codigo IN ('DISPONIBLE','ASIGNADO','EN_REPARACION','DESCARTADO')),
    nombre             VARCHAR(40)   NOT NULL
);

CREATE TABLE tipos_documento (
    id_tipo_documento  SMALLINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo             VARCHAR(20)   NOT NULL UNIQUE,           -- ACTA_ENTREGA, FACTURA, GARANTIA, ...
    nombre             VARCHAR(60)   NOT NULL
);

-- ---------------------------------------------------------------------
-- 2.8 EQUIPOS (tabla principal) → RI-01, RI-07, RRN-01, RRN-02, RRN-08
-- ---------------------------------------------------------------------
CREATE TABLE equipos (
    id_equipo              INTEGER       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa_soporte     INTEGER       NOT NULL REFERENCES empresas_soporte(id_empresa_soporte) ON DELETE RESTRICT,
    id_cliente_propietario INTEGER       NULL,                  -- NULL = stock propio de la empresa de soporte
    id_modelo              INTEGER       NOT NULL REFERENCES modelos(id_modelo)        ON DELETE RESTRICT,
    id_estado              SMALLINT      NOT NULL REFERENCES estados_equipo(id_estado) ON DELETE RESTRICT,
    codigo_activo          VARCHAR(20)   NOT NULL,              -- se genera solo: EQ-000001
    numero_serie           VARCHAR(60)   NULL,                  -- obligatorio si el tipo lo pide (trigger fn_equipos_before)
    codigo_qr              UUID          NOT NULL DEFAULT gen_random_uuid() UNIQUE,  -- lo que va dentro del QR
    especificaciones       TEXT,
    fecha_compra           DATE,
    costo_compra           NUMERIC(10,2) CHECK (costo_compra >= 0),
    fecha_fin_garantia     DATE,
    observaciones          TEXT,
    id_usuario_registro    INTEGER       NOT NULL REFERENCES usuarios(id_usuario) ON DELETE RESTRICT,
    created_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_equipo_serie  UNIQUE (id_empresa_soporte, numero_serie),     -- RRN-02
    CONSTRAINT uq_equipo_codigo UNIQUE (id_empresa_soporte, codigo_activo),    -- RRN-01
    CONSTRAINT uq_equipo_tenant UNIQUE (id_equipo, id_empresa_soporte),
    CONSTRAINT ck_equipo_garantia CHECK (fecha_fin_garantia IS NULL OR fecha_compra IS NULL OR fecha_fin_garantia >= fecha_compra),
    -- FK compuesta: el cliente propietario tiene que ser del MISMO tenant (aislamiento RNF-S06)
    CONSTRAINT fk_equipo_cliente_tenant FOREIGN KEY (id_cliente_propietario, id_empresa_soporte)
        REFERENCES empresas_cliente(id_cliente, id_empresa_soporte) ON DELETE RESTRICT
);
COMMENT ON TABLE equipos IS 'Activos TI (laptops, PCs, celulares, monitores, impresoras, teclados, mouses, etc.). El tipo sale del modelo. No se borran: se pasan a DESCARTADO.';
COMMENT ON COLUMN equipos.codigo_qr IS 'UUID aleatorio que se codifica en la etiqueta QR (no se puede adivinar).';

-- ---------------------------------------------------------------------
-- 2.9 ASIGNACIONES (N:M equipos ↔ empresas_cliente, con atributos)
--     Una fila = una asignación; la devolución cierra la misma fila.
--     → RI-03, RI-04, RRN-04, RRN-05, RRN-06, CU-07, CU-09
-- ---------------------------------------------------------------------
CREATE TABLE asignaciones (
    id_asignacion          INTEGER       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_equipo              INTEGER       NOT NULL REFERENCES equipos(id_equipo)          ON DELETE RESTRICT,
    id_cliente             INTEGER       NOT NULL REFERENCES empresas_cliente(id_cliente) ON DELETE RESTRICT,
    id_colaborador         INTEGER       NULL,                  -- usuario final que recibe el equipo
    id_tecnico             INTEGER       NOT NULL REFERENCES usuarios(id_usuario) ON DELETE RESTRICT,  -- técnico responsable
    id_usuario_registro    INTEGER       NOT NULL REFERENCES usuarios(id_usuario) ON DELETE RESTRICT,  -- coordinador que registra
    fecha_asignacion       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    ubicacion              VARCHAR(150),                        -- sede / oficina donde queda el equipo
    observaciones          TEXT,
    -- datos de la devolución (NULL mientras el equipo siga asignado)
    fecha_devolucion       TIMESTAMPTZ   NULL,
    id_estado_devolucion   SMALLINT      NULL REFERENCES estados_equipo(id_estado) ON DELETE RESTRICT,
    id_usuario_devolucion  INTEGER       NULL REFERENCES usuarios(id_usuario)       ON DELETE RESTRICT,
    observaciones_devolucion TEXT,
    CONSTRAINT uq_asignacion_equipo UNIQUE (id_asignacion, id_equipo),
    -- el colaborador tiene que pertenecer al cliente de la asignación
    CONSTRAINT fk_asig_colaborador_cliente FOREIGN KEY (id_colaborador, id_cliente)
        REFERENCES colaboradores(id_colaborador, id_cliente) ON DELETE RESTRICT,
    CONSTRAINT ck_asig_fechas CHECK (fecha_devolucion IS NULL OR fecha_devolucion >= fecha_asignacion),
    -- o no hay devolución, o están TODOS sus datos
    CONSTRAINT ck_asig_devolucion_completa CHECK (
        (fecha_devolucion IS NULL AND id_estado_devolucion IS NULL AND id_usuario_devolucion IS NULL)
     OR (fecha_devolucion IS NOT NULL AND id_estado_devolucion IS NOT NULL AND id_usuario_devolucion IS NOT NULL)
    )
);
COMMENT ON TABLE asignaciones IS 'Entrega de un equipo a un cliente/colaborador y su devolución.';

-- ---------------------------------------------------------------------
-- 2.10 DOCUMENTOS (actas, facturas, garantías) → RI-06, CU-05, CU-06, CU-08
--      El archivo se guarda en Supabase Storage; aquí va solo la ruta.
-- ---------------------------------------------------------------------
CREATE TABLE documentos (
    id_documento       INTEGER       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_equipo          INTEGER       NOT NULL REFERENCES equipos(id_equipo) ON DELETE RESTRICT,
    id_asignacion      INTEGER       NULL,                      -- solo para actas de entrega/devolución
    id_tipo_documento  SMALLINT      NOT NULL REFERENCES tipos_documento(id_tipo_documento) ON DELETE RESTRICT,
    nombre_archivo     VARCHAR(255)  NOT NULL,
    ruta_archivo       VARCHAR(500)  NOT NULL UNIQUE,
    tipo_mime          VARCHAR(100)  NOT NULL CHECK (tipo_mime IN ('application/pdf','image/jpeg','image/png')),
    tamano_bytes       INTEGER       NOT NULL CHECK (tamano_bytes > 0 AND tamano_bytes <= 10485760),  -- máx 10 MB
    descripcion        VARCHAR(255),
    id_usuario_subida  INTEGER       NOT NULL REFERENCES usuarios(id_usuario) ON DELETE RESTRICT,
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    -- si el documento es de una asignación, esa asignación debe ser del MISMO equipo
    CONSTRAINT fk_doc_asignacion_equipo FOREIGN KEY (id_asignacion, id_equipo)
        REFERENCES asignaciones(id_asignacion, id_equipo) ON DELETE RESTRICT
);

-- ---------------------------------------------------------------------
-- 2.11 MOVIMIENTOS (historial del equipo, inmutable) → RI-05, RRN-07, CU-11
-- ---------------------------------------------------------------------
CREATE TABLE movimientos (
    id_movimiento      BIGINT        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_equipo          INTEGER       NOT NULL REFERENCES equipos(id_equipo) ON DELETE RESTRICT,
    tipo_movimiento    VARCHAR(20)   NOT NULL CHECK (tipo_movimiento IN ('REGISTRO','ASIGNACION','DEVOLUCION','CAMBIO_ESTADO','MANTENIMIENTO')),
    id_estado_anterior SMALLINT      NULL     REFERENCES estados_equipo(id_estado) ON DELETE RESTRICT,
    id_estado_nuevo    SMALLINT      NOT NULL REFERENCES estados_equipo(id_estado) ON DELETE RESTRICT,
    id_asignacion      INTEGER       NULL,
    id_usuario         INTEGER       NOT NULL REFERENCES usuarios(id_usuario) ON DELETE RESTRICT,
    observacion        TEXT,
    fecha              TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT fk_mov_asignacion_equipo FOREIGN KEY (id_asignacion, id_equipo)
        REFERENCES asignaciones(id_asignacion, id_equipo) ON DELETE RESTRICT
);
COMMENT ON TABLE movimientos IS 'Bitácora de lo que le pasa a cada equipo. Se llena con triggers y no se puede editar ni borrar.';

-- ---------------------------------------------------------------------
-- 2.12 AUDITORIA (quién, qué, cuándo y desde dónde) → RI-09, RRN-10, CU-18
-- ---------------------------------------------------------------------
CREATE TABLE auditoria (
    id_auditoria       BIGINT        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa_soporte INTEGER       NULL REFERENCES empresas_soporte(id_empresa_soporte) ON DELETE RESTRICT,
    id_usuario         INTEGER       NULL REFERENCES usuarios(id_usuario) ON DELETE RESTRICT,
    accion             VARCHAR(10)   NOT NULL CHECK (accion IN ('INSERT','UPDATE','DELETE','LOGIN','LOGOUT')),
    tabla_afectada     VARCHAR(50),
    id_registro        BIGINT,
    datos_anteriores   JSONB,
    datos_nuevos       JSONB,
    ip_origen          INET,
    fecha              TIMESTAMPTZ   NOT NULL DEFAULT now()
);
COMMENT ON TABLE auditoria IS 'Log de operaciones. Solo lectura para el Auditor Interno; no se puede modificar.';


-- =====================================================================
-- 3. ÍNDICES (columnas usadas en WHERE, JOIN y ORDER BY)
--    Las PK y UNIQUE ya crean su propio índice automáticamente.
-- =====================================================================
-- Multi-tenant
CREATE INDEX idx_clientes_empresa        ON empresas_cliente (id_empresa_soporte);
CREATE INDEX idx_colaboradores_cliente   ON colaboradores (id_cliente);
CREATE INDEX idx_usuarios_empresa        ON usuarios (id_empresa_soporte);
CREATE INDEX idx_usuarios_rol            ON usuarios (id_rol);
CREATE UNIQUE INDEX uq_usuarios_email    ON usuarios (lower(email));        -- login sin importar mayúsculas
CREATE INDEX idx_rol_permiso_permiso     ON rol_permiso (id_permiso);

-- Catálogos
CREATE INDEX idx_modelos_marca           ON modelos (id_marca);
CREATE INDEX idx_modelos_tipo            ON modelos (id_tipo_equipo);

-- Equipos: búsqueda < 3 s (RNF-E01 / OBN-02)
CREATE INDEX idx_equipos_empresa_estado  ON equipos (id_empresa_soporte, id_estado);
CREATE INDEX idx_equipos_cliente         ON equipos (id_cliente_propietario);
CREATE INDEX idx_equipos_modelo          ON equipos (id_modelo);
CREATE INDEX idx_equipos_serie_trgm      ON equipos USING gin (numero_serie  gin_trgm_ops);  -- buscar "5CD2" dentro de la serie
CREATE INDEX idx_equipos_codigo_trgm     ON equipos USING gin (codigo_activo gin_trgm_ops);

-- Asignaciones
CREATE UNIQUE INDEX uq_asignacion_activa ON asignaciones (id_equipo) WHERE fecha_devolucion IS NULL;  -- RRN-05
CREATE INDEX idx_asig_equipo_fecha       ON asignaciones (id_equipo, fecha_asignacion DESC);
CREATE INDEX idx_asig_cliente            ON asignaciones (id_cliente);
CREATE INDEX idx_asig_colaborador        ON asignaciones (id_colaborador);
CREATE INDEX idx_asig_tecnico            ON asignaciones (id_tecnico);

-- Documentos, historial y auditoría
CREATE INDEX idx_documentos_equipo       ON documentos (id_equipo);
CREATE INDEX idx_documentos_asignacion   ON documentos (id_asignacion);
CREATE INDEX idx_movimientos_equipo      ON movimientos (id_equipo, fecha DESC);
CREATE INDEX idx_auditoria_fecha         ON auditoria (fecha DESC);
CREATE INDEX idx_auditoria_usuario       ON auditoria (id_usuario);
CREATE INDEX idx_auditoria_empresa       ON auditoria (id_empresa_soporte, fecha DESC);
CREATE INDEX idx_auditoria_registro      ON auditoria (tabla_afectada, id_registro);


-- =====================================================================
-- 4. FUNCIONES Y TRIGGERS
-- =====================================================================
-- El backend, al abrir cada transacción, debe indicar quién está operando:
--    SELECT set_config('app.id_usuario', '5', true);
--    SELECT set_config('app.ip', '190.12.34.56', true);
-- Con eso la auditoría sabe quién hizo cada cambio.
-- ---------------------------------------------------------------------

-- 4.1 Devuelve el id de un estado a partir de su código
CREATE FUNCTION fn_id_estado(p_codigo VARCHAR) RETURNS SMALLINT
LANGUAGE sql STABLE AS $$
    SELECT id_estado FROM estados_equipo WHERE codigo = p_codigo;
$$;

-- 4.2 Actualiza updated_at automáticamente
CREATE FUNCTION fn_set_updated_at() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_empresas_soporte_upd BEFORE UPDATE ON empresas_soporte FOR EACH ROW EXECUTE FUNCTION fn_set_updated_at();
CREATE TRIGGER trg_empresas_cliente_upd BEFORE UPDATE ON empresas_cliente FOR EACH ROW EXECUTE FUNCTION fn_set_updated_at();
CREATE TRIGGER trg_usuarios_upd         BEFORE UPDATE ON usuarios         FOR EACH ROW EXECUTE FUNCTION fn_set_updated_at();

-- 4.3 EQUIPOS - antes de insertar/actualizar
--     · estado inicial DISPONIBLE (RRN-03)
--     · código de activo automático (RC-02)
--     · no se puede crear un equipo ya "ASIGNADO" (eso lo hace la asignación)
--     · el usuario que registra debe ser del mismo tenant
CREATE FUNCTION fn_equipos_before() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.id_estado IS NULL THEN
            NEW.id_estado := fn_id_estado('DISPONIBLE');
        END IF;
        IF NEW.id_estado = fn_id_estado('ASIGNADO') THEN
            RAISE EXCEPTION 'Un equipo nuevo no puede registrarse como ASIGNADO; use una asignación.';
        END IF;
        IF NEW.codigo_activo IS NULL THEN
            NEW.codigo_activo := 'EQ-' || lpad(NEW.id_equipo::text, 6, '0');
        END IF;
        NEW.numero_serie := NULLIF(btrim(NEW.numero_serie), '');
        IF NEW.numero_serie IS NULL AND (SELECT te.requiere_serie
                                          FROM modelos mo JOIN tipos_equipo te ON te.id_tipo_equipo = mo.id_tipo_equipo
                                          WHERE mo.id_modelo = NEW.id_modelo) THEN
            RAISE EXCEPTION 'Este tipo de equipo requiere número de serie.';
        END IF;
        IF NOT EXISTS (SELECT 1 FROM usuarios u
                       WHERE u.id_usuario = NEW.id_usuario_registro
                         AND u.id_empresa_soporte = NEW.id_empresa_soporte) THEN
            RAISE EXCEPTION 'El usuario % no pertenece a la empresa de soporte %', NEW.id_usuario_registro, NEW.id_empresa_soporte;
        END IF;
    ELSE  -- UPDATE
        IF NEW.id_empresa_soporte <> OLD.id_empresa_soporte THEN
            RAISE EXCEPTION 'No se puede mover un equipo a otra empresa de soporte.';
        END IF;
        NEW.numero_serie := NULLIF(btrim(NEW.numero_serie), '');
        IF NEW.numero_serie IS NULL AND (SELECT te.requiere_serie
                                          FROM modelos mo JOIN tipos_equipo te ON te.id_tipo_equipo = mo.id_tipo_equipo
                                          WHERE mo.id_modelo = NEW.id_modelo) THEN
            RAISE EXCEPTION 'Este tipo de equipo requiere número de serie.';
        END IF;
        NEW.updated_at := now();
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER trg_equipos_before BEFORE INSERT OR UPDATE ON equipos
    FOR EACH ROW EXECUTE FUNCTION fn_equipos_before();

-- 4.4 EQUIPOS - después de insertar: primer movimiento del historial
CREATE FUNCTION fn_equipos_after_insert() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO movimientos (id_equipo, tipo_movimiento, id_estado_anterior, id_estado_nuevo, id_usuario, observacion)
    VALUES (NEW.id_equipo, 'REGISTRO', NULL, NEW.id_estado, NEW.id_usuario_registro, 'Registro inicial del equipo');
    RETURN NULL;
END;
$$;
CREATE TRIGGER trg_equipos_after_insert AFTER INSERT ON equipos
    FOR EACH ROW EXECUTE FUNCTION fn_equipos_after_insert();

-- 4.5 ASIGNACIONES - validaciones antes de guardar
CREATE FUNCTION fn_asignaciones_before() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    v_tenant    INTEGER;
    v_estado    SMALLINT;
BEGIN
    SELECT id_empresa_soporte, id_estado INTO v_tenant, v_estado
    FROM equipos WHERE id_equipo = NEW.id_equipo
    FOR UPDATE;                                   -- evita que dos personas asignen el mismo equipo a la vez

    IF TG_OP = 'INSERT' THEN
        -- RRN-04: solo equipos DISPONIBLES
        IF v_estado <> fn_id_estado('DISPONIBLE') THEN
            RAISE EXCEPTION 'El equipo % no está DISPONIBLE, no se puede asignar.', NEW.id_equipo;
        END IF;
        IF NEW.fecha_devolucion IS NOT NULL THEN
            RAISE EXCEPTION 'Una asignación nueva no puede venir con fecha de devolución.';
        END IF;
        -- aislamiento multi-tenant: cliente, técnico y coordinador del mismo tenant que el equipo
        IF NOT EXISTS (SELECT 1 FROM empresas_cliente WHERE id_cliente = NEW.id_cliente AND id_empresa_soporte = v_tenant) THEN
            RAISE EXCEPTION 'El cliente % no pertenece a la misma empresa de soporte que el equipo.', NEW.id_cliente;
        END IF;
        IF NOT EXISTS (SELECT 1 FROM usuarios WHERE id_usuario = NEW.id_tecnico AND id_empresa_soporte = v_tenant) THEN
            RAISE EXCEPTION 'El técnico % no pertenece a la misma empresa de soporte que el equipo.', NEW.id_tecnico;
        END IF;
        IF NOT EXISTS (SELECT 1 FROM usuarios WHERE id_usuario = NEW.id_usuario_registro AND id_empresa_soporte = v_tenant) THEN
            RAISE EXCEPTION 'El usuario % no pertenece a la misma empresa de soporte que el equipo.', NEW.id_usuario_registro;
        END IF;

    ELSIF TG_OP = 'UPDATE' THEN
        IF OLD.fecha_devolucion IS NOT NULL THEN
            RAISE EXCEPTION 'La asignación % ya fue cerrada y no se puede modificar.', OLD.id_asignacion;
        END IF;
        IF NEW.id_equipo <> OLD.id_equipo OR NEW.id_cliente <> OLD.id_cliente THEN
            RAISE EXCEPTION 'No se puede cambiar el equipo ni el cliente de una asignación; registre una nueva.';
        END IF;
        IF NEW.fecha_devolucion IS NOT NULL THEN
            IF NEW.id_estado_devolucion IS NULL OR NEW.id_usuario_devolucion IS NULL THEN
                RAISE EXCEPTION 'Para registrar la devolución indique el estado del equipo y el usuario que la recibe.';
            END IF;
            -- RRN-06: al devolver solo puede quedar DISPONIBLE, EN_REPARACION o DESCARTADO
            IF NEW.id_estado_devolucion = fn_id_estado('ASIGNADO') THEN
                RAISE EXCEPTION 'El estado de devolución no puede ser ASIGNADO.';
            END IF;
            IF NOT EXISTS (SELECT 1 FROM usuarios WHERE id_usuario = NEW.id_usuario_devolucion AND id_empresa_soporte = v_tenant) THEN
                RAISE EXCEPTION 'El usuario que registra la devolución no pertenece a la empresa de soporte del equipo.';
            END IF;
        END IF;
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER trg_asignaciones_before BEFORE INSERT OR UPDATE ON asignaciones
    FOR EACH ROW EXECUTE FUNCTION fn_asignaciones_before();

-- 4.6 ASIGNACIONES - después de guardar: cambia estado del equipo + historial
--     RC-03 (asignar → ASIGNADO) y RC-04 (devolver → según condición)
CREATE FUNCTION fn_asignaciones_after() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    v_asignado SMALLINT := fn_id_estado('ASIGNADO');
BEGIN
    IF TG_OP = 'INSERT' THEN
        UPDATE equipos SET id_estado = v_asignado WHERE id_equipo = NEW.id_equipo;
        INSERT INTO movimientos (id_equipo, tipo_movimiento, id_estado_anterior, id_estado_nuevo, id_asignacion, id_usuario, observacion, fecha)
        VALUES (NEW.id_equipo, 'ASIGNACION', fn_id_estado('DISPONIBLE'), v_asignado, NEW.id_asignacion,
                NEW.id_usuario_registro, NEW.observaciones, NEW.fecha_asignacion);

    ELSIF TG_OP = 'UPDATE' AND OLD.fecha_devolucion IS NULL AND NEW.fecha_devolucion IS NOT NULL THEN
        UPDATE equipos SET id_estado = NEW.id_estado_devolucion WHERE id_equipo = NEW.id_equipo;
        INSERT INTO movimientos (id_equipo, tipo_movimiento, id_estado_anterior, id_estado_nuevo, id_asignacion, id_usuario, observacion, fecha)
        VALUES (NEW.id_equipo, 'DEVOLUCION', v_asignado, NEW.id_estado_devolucion, NEW.id_asignacion,
                NEW.id_usuario_devolucion, NEW.observaciones_devolucion, NEW.fecha_devolucion);
    END IF;
    RETURN NULL;
END;
$$;
CREATE TRIGGER trg_asignaciones_after AFTER INSERT OR UPDATE ON asignaciones
    FOR EACH ROW EXECUTE FUNCTION fn_asignaciones_after();

-- 4.7 Cambio manual de estado (CU-10). El backend debe usar esta función
--     en vez de hacer UPDATE directo, así queda en el historial.
CREATE FUNCTION fn_cambiar_estado_equipo(
    p_id_equipo  INTEGER,
    p_codigo     VARCHAR,
    p_id_usuario INTEGER,
    p_obs        TEXT DEFAULT NULL
) RETURNS VOID
LANGUAGE plpgsql AS $$
DECLARE
    v_actual SMALLINT;
    v_nuevo  SMALLINT := fn_id_estado(p_codigo);
    v_tipo   VARCHAR(20);
BEGIN
    IF v_nuevo IS NULL THEN
        RAISE EXCEPTION 'Estado % no existe.', p_codigo;
    END IF;
    IF p_codigo = 'ASIGNADO' THEN
        RAISE EXCEPTION 'Para asignar un equipo registre una asignación (CU-07).';
    END IF;

    SELECT id_estado INTO v_actual FROM equipos WHERE id_equipo = p_id_equipo FOR UPDATE;
    IF v_actual IS NULL THEN
        RAISE EXCEPTION 'Equipo % no existe.', p_id_equipo;
    END IF;
    IF v_actual = fn_id_estado('ASIGNADO') THEN
        RAISE EXCEPTION 'El equipo está ASIGNADO; primero registre la devolución (CU-09).';
    END IF;
    IF v_actual = fn_id_estado('DESCARTADO') THEN
        RAISE EXCEPTION 'El equipo ya fue DESCARTADO; su estado es final.';
    END IF;
    IF v_actual = v_nuevo THEN
        RETURN;  -- no hay cambio
    END IF;

    v_tipo := CASE WHEN p_codigo = 'EN_REPARACION' THEN 'MANTENIMIENTO' ELSE 'CAMBIO_ESTADO' END;

    UPDATE equipos SET id_estado = v_nuevo WHERE id_equipo = p_id_equipo;
    INSERT INTO movimientos (id_equipo, tipo_movimiento, id_estado_anterior, id_estado_nuevo, id_usuario, observacion)
    VALUES (p_id_equipo, v_tipo, v_actual, v_nuevo, p_id_usuario, p_obs);
END;
$$;

-- 4.8 Movimientos y auditoría NO se pueden modificar ni borrar (RRN-10)
CREATE FUNCTION fn_bloquear_cambios() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'La tabla % es de solo lectura: no se permite %.', TG_TABLE_NAME, TG_OP;
END;
$$;
CREATE TRIGGER trg_movimientos_inmutable BEFORE UPDATE OR DELETE ON movimientos
    FOR EACH ROW EXECUTE FUNCTION fn_bloquear_cambios();
CREATE TRIGGER trg_auditoria_inmutable BEFORE UPDATE OR DELETE ON auditoria
    FOR EACH ROW EXECUTE FUNCTION fn_bloquear_cambios();

-- 4.9 Auditoría genérica (RC-11, RG-04). TG_ARGV[0] = nombre de la PK
CREATE FUNCTION fn_auditar() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    v_old     JSONB := CASE WHEN TG_OP IN ('UPDATE','DELETE') THEN to_jsonb(OLD) END;
    v_new     JSONB := CASE WHEN TG_OP IN ('INSERT','UPDATE') THEN to_jsonb(NEW) END;
    v_fila    JSONB := COALESCE(v_new, v_old);
    v_usuario INTEGER := NULLIF(current_setting('app.id_usuario', true), '')::INTEGER;
    v_ip      INET    := NULLIF(current_setting('app.ip', true), '')::INET;
    v_tenant  INTEGER;
BEGIN
    -- nunca guardar el hash de la contraseña en la auditoría
    v_old := v_old - 'password_hash';
    v_new := v_new - 'password_hash';

    v_tenant := COALESCE(
        (v_fila ->> 'id_empresa_soporte')::INTEGER,
        (SELECT id_empresa_soporte FROM usuarios WHERE id_usuario = v_usuario)
    );

    INSERT INTO auditoria (id_empresa_soporte, id_usuario, accion, tabla_afectada, id_registro,
                           datos_anteriores, datos_nuevos, ip_origen)
    VALUES (v_tenant, v_usuario, TG_OP, TG_TABLE_NAME, (v_fila ->> TG_ARGV[0])::BIGINT,
            v_old, v_new, v_ip);
    RETURN NULL;
END;
$$;
CREATE TRIGGER trg_aud_equipos          AFTER INSERT OR UPDATE OR DELETE ON equipos          FOR EACH ROW EXECUTE FUNCTION fn_auditar('id_equipo');
CREATE TRIGGER trg_aud_asignaciones     AFTER INSERT OR UPDATE OR DELETE ON asignaciones     FOR EACH ROW EXECUTE FUNCTION fn_auditar('id_asignacion');
CREATE TRIGGER trg_aud_documentos       AFTER INSERT OR UPDATE OR DELETE ON documentos       FOR EACH ROW EXECUTE FUNCTION fn_auditar('id_documento');
CREATE TRIGGER trg_aud_usuarios         AFTER INSERT OR UPDATE OR DELETE ON usuarios         FOR EACH ROW EXECUTE FUNCTION fn_auditar('id_usuario');
CREATE TRIGGER trg_aud_empresas_cliente AFTER INSERT OR UPDATE OR DELETE ON empresas_cliente FOR EACH ROW EXECUTE FUNCTION fn_auditar('id_cliente');
CREATE TRIGGER trg_aud_colaboradores    AFTER INSERT OR UPDATE OR DELETE ON colaboradores    FOR EACH ROW EXECUTE FUNCTION fn_auditar('id_colaborador');


-- =====================================================================
-- 5. VISTAS (reportes CU-12, CU-13, CU-14 y ficha del QR CU-03)
--    security_invoker = true para que respeten RLS si se activa.
-- =====================================================================

-- 5.1 Inventario completo con la asignación vigente
CREATE VIEW v_inventario_equipos WITH (security_invoker = true) AS
SELECT
    e.id_equipo,
    e.id_empresa_soporte,
    e.codigo_activo,
    e.codigo_qr,
    e.numero_serie,
    te.nombre                                   AS tipo_equipo,
    te.categoria                                AS categoria_equipo,
    ma.nombre                                   AS marca,
    mo.nombre                                   AS modelo,
    es.codigo                                   AS estado,
    cp.razon_social                             AS cliente_propietario,
    ca.razon_social                             AS cliente_asignado,
    co.nombres || ' ' || co.apellidos           AS colaborador_asignado,
    tec.nombres || ' ' || tec.apellidos         AS tecnico_responsable,
    a.ubicacion,
    a.fecha_asignacion,
    e.fecha_fin_garantia,
    (e.fecha_fin_garantia >= CURRENT_DATE)      AS garantia_vigente
FROM equipos e
JOIN modelos        mo  ON mo.id_modelo       = e.id_modelo
JOIN marcas         ma  ON ma.id_marca        = mo.id_marca
JOIN tipos_equipo   te  ON te.id_tipo_equipo  = mo.id_tipo_equipo
JOIN estados_equipo es  ON es.id_estado       = e.id_estado
LEFT JOIN empresas_cliente cp  ON cp.id_cliente = e.id_cliente_propietario
LEFT JOIN asignaciones     a   ON a.id_equipo   = e.id_equipo AND a.fecha_devolucion IS NULL
LEFT JOIN empresas_cliente ca  ON ca.id_cliente = a.id_cliente
LEFT JOIN colaboradores    co  ON co.id_colaborador = a.id_colaborador
LEFT JOIN usuarios         tec ON tec.id_usuario    = a.id_tecnico;

-- 5.2 Disponibilidad por empresa de soporte y estado (CU-13)
CREATE VIEW v_disponibilidad WITH (security_invoker = true) AS
SELECT
    e.id_empresa_soporte,
    es.codigo        AS estado,
    COUNT(*)         AS cantidad
FROM equipos e
JOIN estados_equipo es ON es.id_estado = e.id_estado
GROUP BY e.id_empresa_soporte, es.codigo;

-- 5.3 Cobro mensual estimado según plan (Lean Canvas). No cuenta equipos descartados.
CREATE VIEW v_facturacion_estimada WITH (security_invoker = true) AS
SELECT
    s.id_empresa_soporte,
    s.razon_social,
    p.nombre                                        AS plan,
    p.precio_por_equipo,
    COUNT(e.id_equipo)                              AS equipos_facturables,
    (COUNT(e.id_equipo) * p.precio_por_equipo)::NUMERIC(10,2) AS monto_mensual_soles
FROM empresas_soporte s
JOIN planes p ON p.id_plan = s.id_plan
LEFT JOIN equipos e ON e.id_empresa_soporte = s.id_empresa_soporte
                   AND e.id_estado <> fn_id_estado('DESCARTADO')
GROUP BY s.id_empresa_soporte, s.razon_social, p.nombre, p.precio_por_equipo;


-- =====================================================================
-- 6. ROW LEVEL SECURITY (OPCIONAL - Supabase)
-- ---------------------------------------------------------------------
-- Si el backend se conecta con un rol que NO es dueño de las tablas,
-- se puede activar esto para que PostgreSQL mismo filtre por tenant.
-- El backend tendría que hacer en cada transacción:
--    SELECT set_config('app.id_empresa_soporte', '1', true);
-- Queda comentado para no complicar las pruebas en local.
-- =====================================================================
-- ALTER TABLE equipos ENABLE ROW LEVEL SECURITY;
-- CREATE POLICY p_equipos_tenant ON equipos
--     USING (id_empresa_soporte = current_setting('app.id_empresa_soporte')::INTEGER);
--
-- ALTER TABLE empresas_cliente ENABLE ROW LEVEL SECURITY;
-- CREATE POLICY p_clientes_tenant ON empresas_cliente
--     USING (id_empresa_soporte = current_setting('app.id_empresa_soporte')::INTEGER);
--
-- ALTER TABLE usuarios ENABLE ROW LEVEL SECURITY;
-- CREATE POLICY p_usuarios_tenant ON usuarios
--     USING (id_empresa_soporte = current_setting('app.id_empresa_soporte')::INTEGER);

-- FIN DEL SCRIPT 01
