package com.hols.activos.service;

import com.hols.activos.Datos;
import com.hols.activos.constant.EstadoEquipo;
import com.hols.activos.constant.RolCodigo;
import com.hols.activos.dao.AsignacionDAO;
import com.hols.activos.dao.EmpresaSoporteDAO;
import com.hols.activos.dao.UsuarioDAO;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.Asignacion;
import com.hols.activos.model.EmpresaSoporte;
import com.hols.activos.util.ActaPdfGenerator;
import com.hols.activos.util.ActaPdfGenerator.DatosActa;
import com.hols.activos.util.QrGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActaServiceTest {

    private static final byte[] PDF = "%PDF-1.4 acta".getBytes();

    @Mock
    private AsignacionDAO asignacionDAO;
    @Mock
    private EmpresaSoporteDAO empresaDAO;
    @Mock
    private ActaPdfGenerator generador;
    @Mock
    private DocumentoService documentoService;
    @Mock
    private ContextoOperacion contexto;
    @Mock
    private UsuarioDAO usuarioDAO;

    private ActaService service;

    @BeforeEach
    void preparar() {
        QrService qr = new QrService(null, new QrGenerator(), contexto, "http://localhost:5500/q/");
        service = new ActaService(asignacionDAO, empresaDAO, usuarioDAO, qr, generador, documentoService, contexto);
    }

    private static Asignacion asignacion() {
        Asignacion a = new Asignacion();
        a.setIdAsignacion(7);
        a.setEquipo(Datos.equipo(2, EstadoEquipo.ASIGNADO));
        a.setCliente(Datos.cliente(1));
        a.setTecnico(Datos.usuario(Datos.TECNICO, RolCodigo.TECNICO));
        // 31/12 a las 23:30 en Lima ya es 1/1 en UTC: el año del acta debe ser el de Lima
        a.setFechaAsignacion(OffsetDateTime.of(2027, 1, 1, 4, 30, 0, 0, ZoneOffset.UTC));
        a.setUbicacion("Almacén Callao");
        return a;
    }

    private void datosExisten() {
        EmpresaSoporte hols = new EmpresaSoporte();
        hols.setRazonSocial("HOLS SYSTEMS PERÚ S.A.C.");
        hols.setRuc("20600000001");
        hols.setEmailContacto("contacto@hols.test");
        when(asignacionDAO.findParaActaByIdAsignacionAndEquipoIdEmpresaSoporte(7, Datos.EMPRESA))
                .thenReturn(Optional.of(asignacion()));
        when(empresaDAO.findById(Datos.EMPRESA)).thenReturn(Optional.of(hols));
        when(generador.generar(any(DatosActa.class))).thenReturn(PDF);
    }

    @Test
    void numeroDelActaUsaElAnioEnHoraDeLima() {
        assertEquals("AE-2026-0007", ActaService.numeroDeActa(asignacion()));
    }

    @Test
    void generaElActaSinGuardarla() {
        when(contexto.usuario()).thenReturn(Datos.coordinador());
        datosExisten();

        ActaService.ActaPdf acta = service.generar(7, false);

        ArgumentCaptor<DatosActa> datos = ArgumentCaptor.forClass(DatosActa.class);
        verify(generador).generar(datos.capture());
        assertEquals("Dell Latitude 5440 (Laptop)", datos.getValue().equipo());
        assertEquals("HOLS SYSTEMS PERÚ S.A.C.", datos.getValue().empresaRazonSocial());
        assertEquals("AE-2026-0007", acta.numero());
        verify(contexto, never()).paraEscritura();
        verify(documentoService, never()).registrarGenerado(any(), any(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void conGuardarQuedaComoDocumentoDelEquipo() {
        when(contexto.paraEscritura()).thenReturn(Datos.coordinador());
        datosExisten();

        service.generar(7, true);

        verify(documentoService).registrarGenerado(any(), eq(7), eq("ACTA_ENTREGA"), eq("AE-2026-0007.pdf"),
                eq(PDF), anyString(), eq(Datos.COORDINADOR));
    }

    @Test
    void noHayActaDeDevolucionSiLaAsignacionSigueAbierta() {
        when(contexto.usuario()).thenReturn(Datos.coordinador());
        when(asignacionDAO.findParaActaByIdAsignacionAndEquipoIdEmpresaSoporte(7, Datos.EMPRESA))
                .thenReturn(Optional.of(asignacion()));

        assertThrows(ReglaNegocioException.class, () -> service.generarDevolucion(7, false));
    }

    @Test
    void elActaDeDevolucionSeGuardaComoActaDevolucion() {
        when(contexto.paraEscritura()).thenReturn(Datos.coordinador());
        datosExisten();
        Asignacion cerrada = asignacion();
        cerrada.setFechaDevolucion(OffsetDateTime.of(2027, 2, 10, 15, 0, 0, 0, ZoneOffset.UTC));
        cerrada.setEstadoDevolucion(Datos.estado(EstadoEquipo.EN_REPARACION));
        cerrada.setIdUsuarioDevolucion(Datos.TECNICO);
        when(asignacionDAO.findParaActaByIdAsignacionAndEquipoIdEmpresaSoporte(7, Datos.EMPRESA))
                .thenReturn(Optional.of(cerrada));
        when(usuarioDAO.findById(Datos.TECNICO)).thenReturn(Optional.of(Datos.usuario(Datos.TECNICO, RolCodigo.TECNICO)));

        ActaService.ActaPdf acta = service.generarDevolucion(7, true);

        assertEquals("AD-2027-0007", acta.numero());
        ArgumentCaptor<DatosActa> datos = ArgumentCaptor.forClass(DatosActa.class);
        verify(generador).generar(datos.capture());
        assertEquals("En reparación", datos.getValue().devolucion().condicion());
        verify(documentoService).registrarGenerado(any(), eq(7), eq("ACTA_DEVOLUCION"), eq("AD-2027-0007.pdf"),
                eq(PDF), anyString(), eq(Datos.COORDINADOR));
    }

    @Test
    void asignacionDeOtraEmpresaNoExiste() {
        when(contexto.usuario()).thenReturn(Datos.coordinador());
        when(asignacionDAO.findParaActaByIdAsignacionAndEquipoIdEmpresaSoporte(anyInt(), any()))
                .thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.generar(7, false));
    }
}
