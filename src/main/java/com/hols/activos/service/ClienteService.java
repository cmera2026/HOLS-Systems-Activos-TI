package com.hols.activos.service;

import com.hols.activos.config.UsuarioActual;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.dao.ColaboradorDAO;
import com.hols.activos.dao.EmpresaClienteDAO;
import com.hols.activos.exception.ConflictoException;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.Colaborador;
import com.hols.activos.model.EmpresaCliente;
import com.hols.activos.model.dto.ClienteDTO.ColaboradorItem;
import com.hols.activos.model.dto.ClienteDTO.ColaboradorRegistro;
import com.hols.activos.model.dto.ClienteDTO.Edicion;
import com.hols.activos.model.dto.ClienteDTO.Item;
import com.hols.activos.model.dto.ClienteDTO.Registro;
import com.hols.activos.util.Textos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Empresas cliente y sus colaboradores. No se borran (tienen equipos e
 * historial): se desactivan con activo = false.
 */
@Service
@Transactional
public class ClienteService {

    private static final Logger log = LoggerFactory.getLogger(ClienteService.class);
    private static final String RECURSO = "Cliente";

    private final EmpresaClienteDAO clienteDAO;
    private final ColaboradorDAO colaboradorDAO;
    private final ContextoOperacion contexto;

    public ClienteService(EmpresaClienteDAO clienteDAO, ColaboradorDAO colaboradorDAO, ContextoOperacion contexto) {
        this.clienteDAO = clienteDAO;
        this.colaboradorDAO = colaboradorDAO;
        this.contexto = contexto;
    }

    @Transactional(readOnly = true)
    public List<Item> listar() {
        return clienteDAO.findByIdEmpresaSoporteOrderByRazonSocial(contexto.empresa()).stream()
                .map(Item::desde)
                .toList();
    }

    @Transactional(readOnly = true)
    public Item obtener(Integer idCliente) {
        return Item.desde(clientePropio(idCliente, contexto.empresa()));
    }

    public Item registrar(Registro datos) {
        UsuarioActual usuario = contexto.paraEscritura();
        String ruc = datos.ruc().trim();
        if (clienteDAO.existsByIdEmpresaSoporteAndRuc(usuario.idEmpresaSoporte(), ruc)) {
            throw new ConflictoException(CodigoError.RUC_DUPLICADO, "Ya existe un cliente con el RUC " + ruc + ".", "ruc");
        }

        EmpresaCliente cliente = new EmpresaCliente();
        cliente.setIdEmpresaSoporte(usuario.idEmpresaSoporte());
        cliente.setRuc(ruc);
        cliente.setRazonSocial(Textos.nombre(datos.razonSocial()));
        cliente.setContactoNombre(Textos.nombre(datos.contactoNombre()));
        cliente.setContactoEmail(emailOpcional(datos.contactoEmail()));
        cliente.setTelefono(Textos.limpio(datos.telefono()));
        cliente.setDireccion(Textos.limpio(datos.direccion()));

        EmpresaCliente guardado = clienteDAO.saveAndFlush(cliente);
        log.info("Cliente {} registrado (id {}) por el usuario {}", ruc, guardado.getIdCliente(), usuario.idUsuario());
        return Item.desde(guardado);
    }

    public Item editar(Integer idCliente, Edicion datos) {
        UsuarioActual usuario = contexto.paraEscritura();
        EmpresaCliente cliente = clientePropio(idCliente, usuario.idEmpresaSoporte());

        if (datos.ruc() != null) {
            String ruc = datos.ruc().trim();
            if (clienteDAO.existsByIdEmpresaSoporteAndRucAndIdClienteNot(usuario.idEmpresaSoporte(), ruc, idCliente)) {
                throw new ConflictoException(CodigoError.RUC_DUPLICADO,
                        "Ya existe un cliente con el RUC " + ruc + ".", "ruc");
            }
            cliente.setRuc(ruc);
        }
        if (Textos.nombre(datos.razonSocial()) != null) {
            cliente.setRazonSocial(Textos.nombre(datos.razonSocial()));
        }
        if (datos.contactoNombre() != null) {
            cliente.setContactoNombre(Textos.nombre(datos.contactoNombre()));
        }
        if (datos.contactoEmail() != null) {
            cliente.setContactoEmail(emailOpcional(datos.contactoEmail()));
        }
        if (datos.telefono() != null) {
            cliente.setTelefono(Textos.limpio(datos.telefono()));
        }
        if (datos.direccion() != null) {
            cliente.setDireccion(Textos.limpio(datos.direccion()));
        }
        if (datos.activo() != null) {
            cliente.setActivo(datos.activo());
        }

        clienteDAO.saveAndFlush(cliente);
        log.info("Cliente {} editado por el usuario {}", idCliente, usuario.idUsuario());
        return Item.desde(cliente);
    }

    @Transactional(readOnly = true)
    public List<ColaboradorItem> colaboradores(Integer idCliente) {
        clientePropio(idCliente, contexto.empresa());
        return colaboradorDAO.findByClienteIdClienteOrderByApellidosAscNombresAsc(idCliente).stream()
                .map(ColaboradorItem::desde)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ColaboradorItem> colaboradoresDeLaEmpresa() {
        return colaboradorDAO.findByClienteIdEmpresaSoporteAndActivoTrueOrderByApellidosAscNombresAsc(contexto.empresa())
                .stream()
                .map(ColaboradorItem::desde)
                .toList();
    }

    public ColaboradorItem registrarColaborador(Integer idCliente, ColaboradorRegistro datos) {
        UsuarioActual usuario = contexto.paraEscritura();
        EmpresaCliente cliente = clientePropio(idCliente, usuario.idEmpresaSoporte());
        String documento = datos.numeroDocumento().trim().toUpperCase();
        if (colaboradorDAO.existsByClienteIdClienteAndNumeroDocumento(idCliente, documento)) {
            throw new ConflictoException(CodigoError.DOCUMENTO_DUPLICADO,
                    "El documento " + documento + " ya está registrado en este cliente.", "numero_documento");
        }

        Colaborador colaborador = new Colaborador();
        colaborador.setCliente(cliente);
        colaborador.setNumeroDocumento(documento);
        colaborador.setNombres(Textos.nombre(datos.nombres()));
        colaborador.setApellidos(Textos.nombre(datos.apellidos()));
        colaborador.setCargo(Textos.nombre(datos.cargo()));
        colaborador.setArea(Textos.nombre(datos.area()));
        colaborador.setEmail(emailOpcional(datos.email()));

        Colaborador guardado = colaboradorDAO.saveAndFlush(colaborador);
        log.info("Colaborador {} registrado en el cliente {}", guardado.getIdColaborador(), idCliente);
        return ColaboradorItem.desde(guardado);
    }

    /** Los colaboradores tampoco se borran: un colaborador que dejó la empresa se desactiva. */
    public ColaboradorItem cambiarEstadoColaborador(Integer idCliente, Integer idColaborador, boolean activo) {
        UsuarioActual usuario = contexto.paraEscritura();
        clientePropio(idCliente, usuario.idEmpresaSoporte());
        Colaborador colaborador = colaboradorDAO.findByIdColaboradorAndClienteIdCliente(idColaborador, idCliente)
                .orElseThrow(() -> new RecursoNoEncontradoException("Colaborador", idColaborador));
        colaborador.setActivo(activo);
        colaboradorDAO.saveAndFlush(colaborador);
        log.info("Colaborador {} {} por el usuario {}", idColaborador, activo ? "activado" : "desactivado",
                usuario.idUsuario());
        return ColaboradorItem.desde(colaborador);
    }

    private EmpresaCliente clientePropio(Integer idCliente, Integer empresa) {
        return clienteDAO.findByIdClienteAndIdEmpresaSoporte(idCliente, empresa)
                .orElseThrow(() -> new RecursoNoEncontradoException(RECURSO, idCliente));
    }

    private static String emailOpcional(String valor) {
        String email = Textos.email(valor);
        if (email != null && !Textos.emailValido(email)) {
            throw new ReglaNegocioException(CodigoError.DATOS_INVALIDOS, "El correo " + email + " no es válido.");
        }
        return email;
    }
}
