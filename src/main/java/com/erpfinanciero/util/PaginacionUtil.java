package com.erpfinanciero.util;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Garantiza un orden determinista en la paginación. Ordenar por una columna con valores
 * repetidos puede duplicar u omitir registros entre páginas; el {@code id} resuelve los empates.
 */
public final class PaginacionUtil {

    private PaginacionUtil() {
        // Clase de utilidades; no se instancia.
    }

    /**
     * Devuelve el {@link Pageable} con {@code id} como último criterio. No lo modifica si ya
     * ordena por {@code id} o si no está paginado.
     *
     * @param pageable  Paginación y ordenamiento solicitados.
     * @param direccion Dirección del desempate.
     * @return Paginación con orden determinista.
     */
    public static Pageable conDesempatePorId(Pageable pageable, Sort.Direction direccion) {
        if (pageable.isUnpaged() || pageable.getSort().getOrderFor("id") != null) {
            return pageable;
        }

        Sort ordenConDesempate = pageable.getSort().and(Sort.by(direccion, "id"));
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), ordenConDesempate);
    }
}
