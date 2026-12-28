package com.erpfinanciero.dtos.reporte;

import java.math.BigDecimal;
import java.util.Arrays;
import lombok.Data;

/**
 * Fila de la matriz de proveedores: subtotal (sin IVA) por mes y total anual. Los montos
 * inician en cero para representar meses sin compras sin valores nulos.
 */
@Data
public class FilaMatrizProveedorDTO {

    private Long proveedorId;

    /** Nombre (Alias) actual del proveedor. */
    private String proveedorNombre;

    /** Subtotal por mes: la posición 0 es enero y la 11 es diciembre. */
    private BigDecimal[] gastosMensuales = new BigDecimal[12];

    private BigDecimal gastoTotalAnual = BigDecimal.ZERO;

    public FilaMatrizProveedorDTO() {
        Arrays.fill(gastosMensuales, BigDecimal.ZERO);
    }
}
