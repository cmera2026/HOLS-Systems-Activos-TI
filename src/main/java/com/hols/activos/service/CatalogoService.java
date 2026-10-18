package com.hols.activos.service;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Maps;
import com.hols.activos.constant.EstadoEquipo;
import com.hols.activos.dao.EstadoEquipoDAO;
import com.hols.activos.dao.MarcaDAO;
import com.hols.activos.dao.ModeloDAO;
import com.hols.activos.dao.TipoDocumentoDAO;
import com.hols.activos.dao.TipoEquipoDAO;
import com.hols.activos.model.EstadoEquipoEntidad;
import com.hols.activos.model.dto.CatalogoDTO.EstadoItem;
import com.hols.activos.model.dto.CatalogoDTO.MarcaItem;
import com.hols.activos.model.dto.CatalogoDTO.ModeloItem;
import com.hols.activos.model.dto.CatalogoDTO.TipoDocumentoItem;
import com.hols.activos.model.dto.CatalogoDTO.TipoEquipoItem;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;

/**
 * Tablas maestras. Casi nunca cambian y se consultan en cada formulario,
 * así que se guardan en memoria unos minutos (Guava).
 */
@Service
@Transactional(readOnly = true)
public class CatalogoService {

    private static final Duration VIGENCIA_CACHE = Duration.ofMinutes(10);

    private final ModeloDAO modeloDAO;

    private final Supplier<List<TipoEquipoItem>> tipos;
    private final Supplier<List<MarcaItem>> marcas;
    private final Supplier<List<TipoDocumentoItem>> tiposDocumento;
    private final Supplier<ImmutableMap<String, EstadoEquipoEntidad>> estados;

    public CatalogoService(TipoEquipoDAO tipoEquipoDAO, MarcaDAO marcaDAO, ModeloDAO modeloDAO,
                           EstadoEquipoDAO estadoDAO, TipoDocumentoDAO tipoDocumentoDAO) {
        this.modeloDAO = modeloDAO;
        this.tipos = enCache(() -> tipoEquipoDAO.findAllByOrderByNombre().stream()
                .map(TipoEquipoItem::desde).collect(ImmutableList.toImmutableList()));
        this.marcas = enCache(() -> marcaDAO.findAllByOrderByNombre().stream()
                .map(MarcaItem::desde).collect(ImmutableList.toImmutableList()));
        this.tiposDocumento = enCache(() -> tipoDocumentoDAO.findAllByOrderByNombre().stream()
                .map(TipoDocumentoItem::desde).collect(ImmutableList.toImmutableList()));
        this.estados = enCache(() -> Maps.uniqueIndex(estadoDAO.findAllByOrderByIdEstado(),
                EstadoEquipoEntidad::getCodigo));
    }

    public List<TipoEquipoItem> tiposEquipo() {
        return tipos.get();
    }

    public List<MarcaItem> marcas() {
        return marcas.get();
    }

    /** Los modelos sí se filtran en cada consulta (por marca y por tipo). */
    public List<ModeloItem> modelos(Short idMarca, Short idTipo) {
        return modeloDAO.buscar(idMarca, idTipo).stream().map(ModeloItem::desde).toList();
    }

    public List<EstadoItem> estados() {
        return estados.get().values().stream().map(EstadoItem::desde).toList();
    }

    public List<TipoDocumentoItem> tiposDocumento() {
        return tiposDocumento.get();
    }

    /**
     * Fila de estados_equipo para usarla como referencia en una relación.
     * Hibernate solo toma su id, por eso no importa que venga de la caché.
     */
    public EstadoEquipoEntidad estado(EstadoEquipo estado) {
        EstadoEquipoEntidad fila = estados.get().get(estado.name());
        if (fila == null) {
            throw new IllegalStateException("Falta el estado " + estado + " en estados_equipo");
        }
        return fila;
    }

    private static <T> Supplier<T> enCache(Supplier<T> carga) {
        return Suppliers.memoizeWithExpiration(carga, VIGENCIA_CACHE);
    }
}
