package com.hols.activos.service;

import com.hols.activos.Datos;
import com.hols.activos.config.UsuarioActual;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.constant.RolCodigo;
import com.hols.activos.dao.PermisoDAO;
import com.hols.activos.dao.RolDAO;
import com.hols.activos.dao.UsuarioDAO;
import com.hols.activos.exception.ConflictoException;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.Permiso;
import com.hols.activos.model.Rol;
import com.hols.activos.model.Usuario;
import com.hols.activos.model.dto.UsuarioDTO.Edicion;
import com.hols.activos.model.dto.UsuarioDTO.Registro;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    private static final Integer ADMIN = 1;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);

    @Mock
    private UsuarioDAO usuarioDAO;
    @Mock
    private RolDAO rolDAO;
    @Mock
    private PermisoDAO permisoDAO;
    @Mock
    private ContextoOperacion contexto;

    private UsuarioService service;

    @BeforeEach
    void preparar() {
        service = new UsuarioService(usuarioDAO, rolDAO, permisoDAO, encoder, contexto);
        lenient().when(contexto.paraEscritura())
                .thenReturn(new UsuarioActual(ADMIN, Datos.EMPRESA, RolCodigo.ADMINISTRADOR.name(), null));
    }

    @Test
    void guardaLaClaveComoHashBcrypt() {
        when(usuarioDAO.existsByEmailIgnoreCase("andrea@hols.test")).thenReturn(false);
        when(rolDAO.findByCodigo("TECNICO")).thenReturn(Optional.of(Datos.rol(RolCodigo.TECNICO)));
        when(usuarioDAO.saveAndFlush(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        service.registrar(new Registro("Andrea", "Chávez", "Andrea@Hols.test", "Hols2026*", "tecnico"));

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioDAO).saveAndFlush(guardado.capture());
        Usuario u = guardado.getValue();
        assertEquals("andrea@hols.test", u.getEmail());
        assertNotEquals("Hols2026*", u.getPasswordHash());
        assertTrue(u.getPasswordHash().startsWith("$2"));
        assertTrue(encoder.matches("Hols2026*", u.getPasswordHash()));
        assertEquals(Datos.EMPRESA, u.getIdEmpresaSoporte());
    }

    @Test
    void unaContrasenaDebilNoSeGuarda() {
        when(usuarioDAO.existsByEmailIgnoreCase("andrea@hols.test")).thenReturn(false);
        when(rolDAO.findByCodigo("TECNICO")).thenReturn(Optional.of(Datos.rol(RolCodigo.TECNICO)));

        ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
                () -> service.registrar(new Registro("Andrea", "Chávez", "andrea@hols.test", "12345678", "TECNICO")));

        assertEquals(CodigoError.PASSWORD_DEBIL, error.getCodigo());
        verify(usuarioDAO, never()).saveAndFlush(any());
    }

    @Test
    void alEditarTampocoSeAceptaUnaContrasenaDebil() {
        Usuario tecnico = Datos.usuario(5, RolCodigo.TECNICO);
        when(usuarioDAO.findByIdUsuarioAndIdEmpresaSoporte(5, Datos.EMPRESA)).thenReturn(Optional.of(tecnico));

        ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
                () -> service.editar(5, new Edicion(null, null, null, "password", null, null)));

        assertEquals(CodigoError.PASSWORD_DEBIL, error.getCodigo());
        verify(usuarioDAO, never()).saveAndFlush(any());
    }

    @Test
    void elCorreoNoSePuedeRepetir() {
        when(usuarioDAO.existsByEmailIgnoreCase("kevin@hols.test")).thenReturn(true);

        ConflictoException error = assertThrows(ConflictoException.class,
                () -> service.registrar(new Registro("Kevin", "Huerta", "kevin@hols.test", "Hols2026*", "TECNICO")));

        assertEquals(CodigoError.EMAIL_DUPLICADO, error.getCodigo());
        verify(usuarioDAO, never()).saveAndFlush(any());
    }

    @Test
    void elAdministradorNoPuedeQuitarseSuPropioRol() {
        Usuario admin = Datos.usuario(ADMIN, RolCodigo.ADMINISTRADOR);
        when(usuarioDAO.findByIdUsuarioAndIdEmpresaSoporte(ADMIN, Datos.EMPRESA)).thenReturn(Optional.of(admin));

        assertThrows(ReglaNegocioException.class,
                () -> service.editar(ADMIN, new Edicion(null, null, null, null, "AUDITOR", null)));
    }

    @Test
    void elAdministradorNoPuedeDesactivarse() {
        Usuario admin = Datos.usuario(ADMIN, RolCodigo.ADMINISTRADOR);
        when(usuarioDAO.findByIdUsuarioAndIdEmpresaSoporte(ADMIN, Datos.EMPRESA)).thenReturn(Optional.of(admin));

        assertThrows(ReglaNegocioException.class,
                () -> service.editar(ADMIN, new Edicion(null, null, null, null, null, false)));
    }

    @Test
    void elAdministradorNoPuedePerderLosPermisosDeGestion() {
        when(rolDAO.findConPermisosByIdRol((short) 1)).thenReturn(Optional.of(Datos.rol(RolCodigo.ADMINISTRADOR)));

        ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
                () -> service.asignarPermisos((short) 1, List.of("EQUIPO_VER", "USUARIO_GESTIONAR")));

        assertTrue(error.getMessage().contains("PERMISO_GESTIONAR"));
        verify(rolDAO, never()).saveAndFlush(any());
    }

    @Test
    void guardarMatrizAplicaCadaRolYDejaVacioElQueNoViene() {
        Rol gerente = Datos.rol(RolCodigo.GERENTE);
        Rol auditor = Datos.rol(RolCodigo.AUDITOR);
        Permiso ver = new Permiso();
        ver.setCodigo("EQUIPO_VER");
        auditor.getPermisos().add(ver);
        when(rolDAO.findConPermisosByOrderByIdRol()).thenReturn(List.of(gerente, auditor));
        when(rolDAO.findConPermisosByIdRol(gerente.getIdRol())).thenReturn(Optional.of(gerente));
        when(rolDAO.findConPermisosByIdRol(auditor.getIdRol())).thenReturn(Optional.of(auditor));
        when(permisoDAO.findByCodigoIn(anyCollection())).thenAnswer(inv -> {
            java.util.Collection<String> codigos = inv.getArgument(0);
            return codigos.contains("EQUIPO_VER") ? List.of(ver) : List.of();
        });

        service.guardarMatriz(java.util.Map.of("GERENTE", java.util.Set.of("EQUIPO_VER")));

        assertEquals(1, gerente.getPermisos().size());
        assertTrue(auditor.getPermisos().isEmpty());
    }

    @Test
    void rechazaPermisosQueNoExisten() {
        Rol tecnico = Datos.rol(RolCodigo.TECNICO);
        Permiso ver = new Permiso();
        ver.setCodigo("EQUIPO_VER");
        when(rolDAO.findConPermisosByIdRol((short) 4)).thenReturn(Optional.of(tecnico));
        when(permisoDAO.findByCodigoIn(anyCollection())).thenReturn(List.of(ver));

        ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
                () -> service.asignarPermisos((short) 4, List.of("EQUIPO_VER", "VOLAR")));

        assertTrue(error.getMessage().contains("VOLAR"));
        verify(rolDAO, never()).saveAndFlush(any());
    }
}
