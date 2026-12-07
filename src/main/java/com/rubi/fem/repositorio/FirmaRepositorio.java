package com.rubi.fem.repositorio;

import com.rubi.fem.modelo.Firma;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FirmaRepositorio extends JpaRepository<Firma, Long> {

    /** Todas las firmas (y códigos) de un documento, en orden de envío. */
    List<Firma> findByDocTipoAndReferenciaIdOrderByEnviadoElAscIdAsc(Firma.TipoDocumento docTipo, Long referenciaId);

    List<Firma> findByDocTipoAndReferenciaIdAndFirmanteAndEstado(Firma.TipoDocumento docTipo, Long referenciaId,
                                                                 Firma.Firmante firmante, Firma.Estado estado);

    boolean existsByDocTipoAndReferenciaIdAndFirmanteAndEstado(Firma.TipoDocumento docTipo, Long referenciaId,
                                                               Firma.Firmante firmante, Firma.Estado estado);

    List<Firma> findByDocTipoAndReferenciaIdAndEstado(Firma.TipoDocumento docTipo, Long referenciaId, Firma.Estado estado);
}
