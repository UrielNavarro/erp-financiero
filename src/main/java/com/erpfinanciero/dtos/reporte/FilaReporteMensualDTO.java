package com.erpfinanciero.dtos.reporte;

import java.math.BigDecimal;
import lombok.Data;

/**
 * Cifras de un mes del reporte de compras o, con {@code mes = 0}, los totales anuales.
 *
 * <p>Los acumuladores inician en cero para que los meses sin actividad no contengan nulos. Solo se
 * contabilizan compras pagadas o pendientes.</p>
 */
@Data
public class FilaReporteMensualDTO {

    /** Número de mes (1 a 12). En la fila de totales anuales vale 0. */
    private Integer mes;

    private Long cantidadCompras = 0L;
    private BigDecimal subtotal = BigDecimal.ZERO;
    private BigDecimal iva = BigDecimal.ZERO;
    private BigDecimal totalComprado = BigDecimal.ZERO;

    /** Cuántas compras del mes siguen en estatus PENDIENTE. */
    private Long comprasPendientes = 0L;

    /** Suma del Total de las compras PENDIENTES del mes, es decir, lo que aún se debe. */
    private BigDecimal montoPorPagar = BigDecimal.ZERO;
}
