package com.erpfinanciero.dtos.proveedor;

import lombok.Data;

/**
 * Criterios de búsqueda del catálogo de proveedores.
 */
@Data
public class FiltroProveedorDTO {

    /**
     * Coincidencia parcial, sin distinguir mayúsculas, contra nombre, RFC o razón social. Si está
     * vacío se devuelve todo el catálogo activo.
     */
    private String texto;
}
