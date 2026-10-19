package com.hols.activos.service;

import com.google.common.collect.ImmutableSet;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.dao.AuditoriaDAO;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.Auditoria;
import com.hols.activos.model.dto.AuditoriaDTO.Cambio;
import com.hols.activos.model.dto.AuditoriaDTO.Detalle;
import com.hols.activos.model.dto.AuditoriaDTO.Item;
import com.hols.activos.model.dto.PaginaRespuesta;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.hols.activos.dao.Especificaciones.todos;

/**
 * Consulta de la auditoría (CU-18). Solo lectura: la tabla no se puede
 * modificar ni desde aquí ni desde la BD.
 */
@Service
@Transactional(readOnly = true)
public class AuditoriaService {

    public static final int POR_PAGINA = 50;
    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");
    private static final ImmutableSet<String> ACCIONES = ImmutableSet.of("INSERT", "UPDATE", "DELETE", "LOGIN", "LOGOUT");

    private static final Logger log = LoggerFactory.getLogger(AuditoriaService.class);

    private final AuditoriaDAO auditoriaDAO;
    private final ContextoOperacion contexto;
    private final JsonMapper jsonMapper;

    public AuditoriaService(AuditoriaDAO auditoriaDAO, ContextoOperacion contexto, JsonMapper jsonMapper) {
        this.auditoriaDAO = auditoriaDAO;
        this.contexto = contexto;
        this.jsonMapper = jsonMapper;
    }

    public PaginaRespuesta<Item> buscar(Integer idUsuario, String tabla, String accion,
                                        LocalDate desde, LocalDate hasta, int pagina) {
        String accionValida = accionValida(accion);
        Integer empresa = contexto.empresa();
        Specification<Auditoria> filtro = todos(
                (root, q, cb) -> cb.equal(root.get("idEmpresaSoporte"), empresa),
                idUsuario == null ? null : (root, q, cb) -> cb.equal(root.get("usuario").get("idUsuario"), idUsuario),
                tabla == null || tabla.isBlank() ? null
                        : (root, q, cb) -> cb.equal(root.get("tablaAfectada"), tabla.trim().toLowerCase(Locale.ROOT)),
                accionValida == null ? null : (root, q, cb) -> cb.equal(root.get("accion"), accionValida),
                desde == null ? null : (root, q, cb) -> cb.greaterThanOrEqualTo(root.get("fecha"),
                        desde.atStartOfDay(ZONA_LIMA).toOffsetDateTime()),
                hasta == null ? null : (root, q, cb) -> cb.lessThan(root.get("fecha"),
                        hasta.plusDays(1).atStartOfDay(ZONA_LIMA).toOffsetDateTime()));

        PageRequest solicitud = PageRequest.of(Math.max(pagina, 1) - 1, POR_PAGINA,
                Sort.by(Sort.Direction.DESC, "fecha", "idAuditoria"));
        return PaginaRespuesta.de(auditoriaDAO.findAll(filtro, solicitud), Item::desde);
    }

    /** Detalle de un registro con los campos de antes y después lado a lado. */
    public Detalle detalle(Long idAuditoria) {
        Auditoria registro = auditoriaDAO.findByIdAuditoriaAndIdEmpresaSoporte(idAuditoria, contexto.empresa())
                .orElseThrow(() -> new RecursoNoEncontradoException("Registro de auditoría", idAuditoria));
        return new Detalle(Item.desde(registro),
                compararCampos(leer(registro.getDatosAnteriores()), leer(registro.getDatosNuevos())));
    }

    /**
     * Une los campos de los dos JSON. En un UPDATE el trigger guarda la fila
     * completa, así que se marcan los que realmente cambiaron.
     */
    static List<Cambio> compararCampos(Map<String, Object> antes, Map<String, Object> despues) {
        Set<String> campos = new LinkedHashSet<>(antes.keySet());
        campos.addAll(despues.keySet());
        List<Cambio> cambios = new ArrayList<>();
        for (String campo : campos) {
            String valorAntes = texto(antes, campo);
            String valorDespues = texto(despues, campo);
            boolean cambio = !antes.isEmpty() && !despues.isEmpty() && !Objects.equals(valorAntes, valorDespues);
            cambios.add(new Cambio(campo, valorAntes, valorDespues, cambio));
        }
        // Lo que cambió va primero; lo demás queda como contexto
        cambios.sort(Comparator.comparing(Cambio::cambio).reversed());
        return cambios;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> leer(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return new LinkedHashMap<>(json(json));
        } catch (RuntimeException e) {
            log.warn("JSON de auditoría ilegible: {}", e.getMessage());
            return Map.of();
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> json(String texto) {
        return jsonMapper.readValue(texto, Map.class);
    }

    private static String texto(Map<String, Object> datos, String campo) {
        if (!datos.containsKey(campo)) {
            return null;
        }
        Object valor = datos.get(campo);
        return valor == null ? "null" : String.valueOf(valor);
    }

    private static String accionValida(String accion) {
        if (accion == null || accion.isBlank()) {
            return null;
        }
        String normalizada = accion.trim().toUpperCase(Locale.ROOT);
        if (!ACCIONES.contains(normalizada)) {
            throw new ReglaNegocioException(CodigoError.DATOS_INVALIDOS, "Acción '" + accion + "' no válida.");
        }
        return normalizada;
    }
}
