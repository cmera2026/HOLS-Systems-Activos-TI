package com.hols.activos.dao;

import com.hols.activos.model.Rol;
import com.hols.activos.model.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** Prueba de integración: las consultas del login y de usuarios por empresa. */
@DataJpaTest
@ActiveProfiles("test")
class UsuarioDAOTest {

    private static final int EMPRESA = 1;

    @Autowired
    private UsuarioDAO usuarioDAO;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void setUp() {
        Rol coordinador = new Rol();
        coordinador.setCodigo("COORDINADOR");
        coordinador.setNombre("Coordinador de Activos");
        em.persist(coordinador);
        usuario("Sofía", "Medina", "coordinador@hols.test", EMPRESA, coordinador);
        usuario("Andrea", "Chávez", "tecnico2@hols.test", EMPRESA, coordinador);
        usuario("Mario", "Cáceres", "admin@andino.test", 2, coordinador);
        em.flush();
        em.clear();
    }

    @Test
    @DisplayName("El login debe encontrar al usuario sin importar mayúsculas")
    void cuandoElCorreoTieneMayusculas_debeEncontrarAlUsuario() {
        // WHEN
        Optional<Usuario> usuario = usuarioDAO.buscarParaLogin("Coordinador@HOLS.test");

        // THEN
        assertThat(usuario).isPresent();
        assertThat(usuario.get().getNombres()).isEqualTo("Sofía");
        assertThat(usuario.get().getRol().getCodigo()).isEqualTo("COORDINADOR");
    }

    @Test
    @DisplayName("Debe detectar un correo ya registrado")
    void cuandoElCorreoYaExiste_debeIndicarlo() {
        // WHEN + THEN
        assertThat(usuarioDAO.existsByEmailIgnoreCase("TECNICO2@hols.test")).isTrue();
        assertThat(usuarioDAO.existsByEmailIgnoreCase("nuevo@hols.test")).isFalse();
    }

    @Test
    @DisplayName("Solo debe listar los usuarios de la propia empresa, ordenados por apellido")
    void cuandoListaPorEmpresa_debeRetornarSoloLosSuyos() {
        // WHEN
        List<Usuario> usuarios = usuarioDAO.findByIdEmpresaSoporteOrderByApellidosAscNombresAsc(EMPRESA);

        // THEN
        assertThat(usuarios).extracting(Usuario::getApellidos).containsExactly("Chávez", "Medina");
    }

    private void usuario(String nombres, String apellidos, String email, int empresa, Rol rol) {
        Usuario usuario = new Usuario();
        usuario.setNombres(nombres);
        usuario.setApellidos(apellidos);
        usuario.setEmail(email);
        usuario.setIdEmpresaSoporte(empresa);
        usuario.setRol(rol);
        usuario.setPasswordHash("$2a$10$hashDePrueba");
        em.persist(usuario);
    }
}
