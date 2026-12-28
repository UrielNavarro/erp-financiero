package com.erpfinanciero.dtos.reporte;

import java.util.List;
import lombok.Data;

/**
 * Reporte mensual completo: doce meses y la fila de totales anuales en una sola respuesta.
 */
@Data
public class ReporteMensualWrapperDTO {

    /** Siempre contiene 12 filas, de enero (posición 0) a diciembre (posición 11). */
    private List<FilaReporteMensualDTO> meses;

    /** Suma anual de todas las columnas de los 12 meses. */
    private FilaReporteMensualDTO totales;
}
