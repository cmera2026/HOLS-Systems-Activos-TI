-- =====================================================================
--  PROYECTO HS-2026-009 · HOLS SYSTEMS PERÚ
--  Script 03: usuario de la aplicación con MÍNIMO PRIVILEGIO
--  Ejecutar como superusuario DESPUÉS de los scripts 01 y 02:
--
--     psql -U postgres -d hols_activos -v clave='LaClaveDeLaApp' -f HS_BD_03_usuario_app.sql
--
--  El backend se conecta con hols_app, nunca con postgres. Si alguien
--  aprovechara una falla de la app, no podría borrar tablas, crear
--  usuarios de BD ni tocar el historial o la auditoría.
-- =====================================================================

-- Crear el usuario si no existe y fijarle la contraseña (sirve también para cambiarla)
-- Los atributos van al crearlo: en Render (sin superusuario) no se pueden tocar después
SELECT format('CREATE ROLE hols_app LOGIN PASSWORD %L NOSUPERUSER NOCREATEDB NOCREATEROLE', :'clave')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'hols_app') \gexec
ALTER ROLE hols_app WITH LOGIN PASSWORD :'clave';

-- Partir de cero: ningún permiso heredado
REVOKE ALL ON ALL TABLES IN SCHEMA public FROM hols_app;
REVOKE ALL ON ALL SEQUENCES IN SCHEMA public FROM hols_app;
REVOKE CREATE ON SCHEMA public FROM hols_app;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;

GRANT CONNECT ON DATABASE hols_activos TO hols_app;
GRANT USAGE ON SCHEMA public TO hols_app;

-- Lectura de todo (tablas y vistas de reportes)
GRANT SELECT ON ALL TABLES IN SCHEMA public TO hols_app;

-- Escritura solo donde el sistema escribe. Nada de DELETE: los registros
-- se desactivan o se cierran, no se borran.
GRANT INSERT, UPDATE ON empresas_cliente, colaboradores, usuarios, equipos, asignaciones, documentos TO hols_app;

-- Historial y auditoría: solo INSERT (los triggers escriben ahí; además
-- fn_bloquear_cambios impide UPDATE y DELETE incluso a un superusuario)
GRANT INSERT ON movimientos, auditoria TO hols_app;

-- Permisos por rol (CU-17): es lo único que se reemplaza borrando filas
GRANT INSERT, DELETE ON rol_permiso TO hols_app;

-- Las columnas IDENTITY usan secuencias
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO hols_app;

-- Resumen para revisar
SELECT table_name, string_agg(privilege_type, ', ' ORDER BY privilege_type) AS permisos
FROM information_schema.role_table_grants
WHERE grantee = 'hols_app'
GROUP BY table_name
ORDER BY table_name;
