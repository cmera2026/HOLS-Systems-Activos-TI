package com.hols.activos.service;

import com.hols.activos.Datos;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.dao.ColaboradorDAO;
import com.hols.activos.dao.EmpresaClienteDAO;
import com.hols.activos.exception.ConflictoException;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.Colaborador;
import com.hols.activos.model.EmpresaCliente;
import com.hols.activos.model.dto.ClienteDTO.ColaboradorRegistro;
import com.hols.activos.model.dto.ClienteDTO.Edicion;
import com.hols.activos.model.dto.ClienteDTO.Item;
import com.hols.activos.model.dto.ClienteDTO.Registro;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClienteServiceTest {

    @Mock
    private EmpresaClienteDAO clienteDAO;
    @Mock
    private ColaboradorDAO colaboradorDAO;
    @Mock
    private ContextoOperacion contexto;

    private ClienteService service;

    @BeforeEach
    void preparar() {
        service = new ClienteService(clienteDAO, colaboradorDAO, contexto);
        lenient().when(contexto.paraEscritura()).thenReturn(Datos.coordinador());
        lenient().when(contexto.empresa()).thenReturn(Datos.EMPRESA);
    }

    @Test
    void registraElClienteEnLaEmpresaDelTokenConDatosLimpios() {
        when(clienteDAO.existsByIdEmpresaSoporteAndRuc(Datos.EMPRESA, "20100000011")).thenReturn(false);
        when(clienteDAO.saveAndFlush(any(EmpresaCliente.class))).thenAnswer(inv -> inv.getArgument(0));

        Item item = service.registrar(new Registro("20100000011", "  Distribuidora   Norte  S.A.C. ",
                null, " Compras@Norte.PE ", null, null));

        ArgumentCaptor<EmpresaCliente> guardado = ArgumentCaptor.forClass(EmpresaCliente.class);
        verify(clienteDAO).saveAndFlush(guardado.capture());
        assertEquals(Datos.EMPRESA, guardado.getValue().getIdEmpresaSoporte());
        assertEquals("Distribuidora Norte S.A.C.", item.razonSocial());
        assertEquals("compras@norte.pe", item.contactoEmail());
    }

    @Test
    void noRepiteRucDentroDeLaMismaEmpresa() {
        when(clienteDAO.existsByIdEmpresaSoporteAndRuc(Datos.EMPRESA, "20100000011")).thenReturn(true);

        ConflictoException error = assertThrows(ConflictoException.class,
                () -> service.registrar(new Registro("20100000011", "Otra", null, null, null, null)));

        assertEquals(CodigoError.RUC_DUPLICADO, error.getCodigo());
        verify(clienteDAO, never()).saveAndFlush(any());
    }

    @Test
    void rechazaCorreosQueLaBdNoAceptaria() {
        when(clienteDAO.existsByIdEmpresaSoporteAndRuc(any(), any())).thenReturn(false);

        assertThrows(ReglaNegocioException.class,
                () -> service.registrar(new Registro("20100000011", "X", null, "contacto@sindominio", null, null)));
    }

    @Test
    void losClientesSeDesactivanEnLugarDeBorrarse() {
        EmpresaCliente cliente = Datos.cliente(1);
        when(clienteDAO.findByIdClienteAndIdEmpresaSoporte(1, Datos.EMPRESA)).thenReturn(Optional.of(cliente));

        Item item = service.editar(1, new Edicion(null, null, null, null, null, null, false));

        assertFalse(item.activo());
        verify(clienteDAO).saveAndFlush(cliente);
    }

    @Test
    void noMuestraClientesDeOtraEmpresa() {
        when(clienteDAO.findByIdClienteAndIdEmpresaSoporte(5, Datos.EMPRESA)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.obtener(5));
    }

    @Test
    void noRepiteDocumentoDeColaboradorEnElMismoCliente() {
        when(clienteDAO.findByIdClienteAndIdEmpresaSoporte(1, Datos.EMPRESA)).thenReturn(Optional.of(Datos.cliente(1)));
        when(colaboradorDAO.existsByClienteIdClienteAndNumeroDocumento(1, "70000001")).thenReturn(true);

        assertThrows(ConflictoException.class, () -> service.registrarColaborador(1,
                new ColaboradorRegistro("70000001", "María", "Gonzales", null, null, null)));
        verify(colaboradorDAO, never()).saveAndFlush(any(Colaborador.class));
    }
}
