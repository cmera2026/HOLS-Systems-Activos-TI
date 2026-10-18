package com.hols.activos;

import com.hols.activos.config.UsuarioActual;
import com.hols.activos.constant.EstadoEquipo;
import com.hols.activos.constant.RolCodigo;
import com.hols.activos.model.EmpresaCliente;
import com.hols.activos.model.Equipo;
import com.hols.activos.model.EstadoEquipoEntidad;
import com.hols.activos.model.Marca;
import com.hols.activos.model.Modelo;
import com.hols.activos.model.Rol;
import com.hols.activos.model.TipoEquipo;
import com.hols.activos.model.Usuario;

import java.util.UUID;

/**
 * Objetos de prueba reutilizables. Imitan los datos de HS_BD_02_datos_prueba.sql
 * (empresa 1 = HOLS, empresa 2 = otro tenant).
 */
public final class Datos {

    public static final Integer EMPRESA = 1;
    public static final Integer OTRA_EMPRESA = 2;
    public static final Integer COORDINADOR = 2;
    public static final Integer TECNICO = 4;

    private Datos() {
    }

    public static UsuarioActual coordinador() {
        return new UsuarioActual(COORDINADOR, EMPRESA, RolCodigo.COORDINADOR.name(), "190.12.34.56");
    }

    public static EstadoEquipoEntidad estado(EstadoEquipo estado) {
        EstadoEquipoEntidad e = new EstadoEquipoEntidad();
        e.setIdEstado((short) (estado.ordinal() + 1));
        e.setCodigo(estado.name());
        e.setNombre(estado.name());
        return e;
    }

    public static Modelo modelo(boolean requiereSerie) {
        TipoEquipo tipo = new TipoEquipo();
        tipo.setIdTipoEquipo((short) 1);
        tipo.setNombre(requiereSerie ? "Laptop" : "Mouse");
        tipo.setCategoria(requiereSerie ? "COMPUTO" : "PERIFERICO");
        tipo.setRequiereSerie(requiereSerie);

        Marca marca = new Marca();
        marca.setIdMarca((short) 1);
        marca.setNombre("Dell");

        Modelo modelo = new Modelo();
        modelo.setIdModelo(1);
        modelo.setNombre(requiereSerie ? "Latitude 5440" : "MS116");
        modelo.setMarca(marca);
        modelo.setTipoEquipo(tipo);
        return modelo;
    }

    public static Equipo equipo(Integer id, EstadoEquipo estado) {
        Equipo e = new Equipo();
        e.setIdEquipo(id);
        e.setIdEmpresaSoporte(EMPRESA);
        e.setCodigoActivo(String.format("EQ-%06d", id));
        e.setCodigoQr(UUID.randomUUID());
        e.setModelo(modelo(true));
        e.setEstado(estado(estado));
        e.setNumeroSerie("DL5440-" + id);
        e.setIdUsuarioRegistro(COORDINADOR);
        return e;
    }

    public static EmpresaCliente cliente(Integer id) {
        EmpresaCliente c = new EmpresaCliente();
        c.setIdCliente(id);
        c.setIdEmpresaSoporte(EMPRESA);
        c.setRuc("2010000001" + id);
        c.setRazonSocial("Distribuidora Norte S.A.C.");
        return c;
    }

    public static Rol rol(RolCodigo codigo) {
        Rol rol = new Rol();
        rol.setIdRol((short) (codigo.ordinal() + 1));
        rol.setCodigo(codigo.name());
        rol.setNombre(codigo.name());
        return rol;
    }

    public static Usuario usuario(Integer id, RolCodigo rol) {
        Usuario u = new Usuario();
        u.setIdUsuario(id);
        u.setIdEmpresaSoporte(EMPRESA);
        u.setRol(rol(rol));
        u.setNombres("Kevin");
        u.setApellidos("Huerta");
        u.setEmail("usuario" + id + "@hols.test");
        u.setPasswordHash("$2a$10$hash");
        return u;
    }
}
