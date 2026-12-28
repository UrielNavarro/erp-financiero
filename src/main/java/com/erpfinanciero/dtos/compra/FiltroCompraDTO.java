package com.erpfinanciero.dtos.compra;

import com.erpfinanciero.model.enums.Estatus;
import com.erpfinanciero.model.enums.FormaPago;
import com.erpfinanciero.model.enums.MetodoPago;
import lombok.Data;

/**
 * Criterios del listado de compras. Todos son opcionales y los presentes se combinan con
 * "y".
 */
@Data
public class FiltroCompraDTO {

    /** Texto a buscar en Folio o RFC del Emisor (coincidencia parcial, sin distinguir mayúsculas). */
    private String texto;

    private Long proveedorId;

    /** Año de la Fecha de Emisión. */
    private Integer anio;

    /** Mes de la Fecha de Emisión (1 a 12). */
    private Integer mes;

    private MetodoPago metodoPago;
    private FormaPago formaPago;
    private Estatus estatus;
}
