package com.hols.activos.model.dto;

import com.hols.activos.model.EstadoEquipoEntidad;
import com.hols.activos.model.Marca;
import com.hols.activos.model.Modelo;
import com.hols.activos.model.TipoDocumento;
import com.hols.activos.model.TipoEquipo;

public final class CatalogoDTO {

    private CatalogoDTO() {
    }

    public record TipoEquipoItem(Short idTipoEquipo, String nombre, String categoria, boolean requiereSerie) {

        public static TipoEquipoItem desde(TipoEquipo t) {
            return new TipoEquipoItem(t.getIdTipoEquipo(), t.getNombre(), t.getCategoria(), t.isRequiereSerie());
        }
    }

    public record MarcaItem(Short idMarca, String nombre) {

        public static MarcaItem desde(Marca m) {
            return new MarcaItem(m.getIdMarca(), m.getNombre());
        }
    }

    public record ModeloItem(Integer idModelo, String nombre, Short idMarca, String marca,
                             Short idTipoEquipo, String tipoEquipo, boolean requiereSerie) {

        public static ModeloItem desde(Modelo m) {
            return new ModeloItem(m.getIdModelo(), m.getNombre(),
                    m.getMarca().getIdMarca(), m.getMarca().getNombre(),
                    m.getTipoEquipo().getIdTipoEquipo(), m.getTipoEquipo().getNombre(),
                    m.getTipoEquipo().isRequiereSerie());
        }
    }

    public record EstadoItem(Short idEstado, String codigo, String nombre) {

        public static EstadoItem desde(EstadoEquipoEntidad e) {
            return new EstadoItem(e.getIdEstado(), e.getCodigo(), e.getNombre());
        }
    }

    public record TipoDocumentoItem(Short idTipoDocumento, String codigo, String nombre) {

        public static TipoDocumentoItem desde(TipoDocumento t) {
            return new TipoDocumentoItem(t.getIdTipoDocumento(), t.getCodigo(), t.getNombre());
        }
    }
}
