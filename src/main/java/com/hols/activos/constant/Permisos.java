package com.hols.activos.constant;

/**
 * Expresiones para @PreAuthorize. Los nombres coinciden con permisos.codigo
 * (ver docs/SEGURIDAD.md). El JWT trae la lista de permisos del rol.
 */
public final class Permisos {

    public static final String EQUIPO_VER = "hasAuthority('EQUIPO_VER')";
    public static final String EQUIPO_CREAR = "hasAuthority('EQUIPO_CREAR')";
    public static final String EQUIPO_EDITAR = "hasAuthority('EQUIPO_EDITAR')";
    public static final String EQUIPO_ESTADO = "hasAuthority('EQUIPO_ESTADO')";
    public static final String QR_GENERAR = "hasAuthority('QR_GENERAR')";
    public static final String HISTORIAL_VER = "hasAuthority('HISTORIAL_VER')";
    public static final String DOC_VER = "hasAuthority('DOC_VER')";
    public static final String DOC_SUBIR = "hasAuthority('DOC_SUBIR')";
    public static final String ASIG_CREAR = "hasAuthority('ASIG_CREAR')";
    public static final String ACTA_GENERAR = "hasAuthority('ACTA_GENERAR')";
    public static final String ASIG_DEVOLVER = "hasAuthority('ASIG_DEVOLVER')";
    public static final String REPORTE_VER = "hasAuthority('REPORTE_VER')";
    public static final String CLIENTE_GESTIONAR = "hasAuthority('CLIENTE_GESTIONAR')";
    public static final String CLIENTE_VER = "hasAnyAuthority('CLIENTE_GESTIONAR', 'EQUIPO_VER')";
    public static final String COLABORADOR_VER = "hasAnyAuthority('CLIENTE_GESTIONAR', 'ASIG_CREAR')";
    public static final String USUARIO_GESTIONAR = "hasAuthority('USUARIO_GESTIONAR')";
    public static final String PERMISO_GESTIONAR = "hasAuthority('PERMISO_GESTIONAR')";
    public static final String AUDITORIA_VER = "hasAuthority('AUDITORIA_VER')";

    /** Lo que no depende de un permiso sino del rol (ej. cobro mensual, solo Administrador). */
    public static final String SOLO_ADMINISTRADOR = "hasAuthority('ROL_ADMINISTRADOR')";

    private Permisos() {
    }
}
