package com.erpfinanciero.controllers;

import com.erpfinanciero.dtos.reporte.FilaMatrizProveedorDTO;
import com.erpfinanciero.dtos.reporte.ReporteMensualWrapperDTO;
import com.erpfinanciero.services.ReporteService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints de solo lectura para reportes, bajo {@code /api/reportes}. El año fiscal es
 * opcional; si no se envía, {@link ReporteService} usa el año en curso.
 *
 * <pre>
 * GET /api/reportes/anios-disponibles                                   Años para los selectores
 * GET /api/reportes/compras/mensual?anio=                               Reporte mensual
 * GET /api/reportes/compras/matriz-proveedores?anio=&amp;ordenarPorGastoDesc=   Matriz por proveedor
 * </pre>
 */
@RestController
@RequestMapping("/api/reportes")
@RequiredArgsConstructor
public class ReporteController {

    private final ReporteService reporteService;

    /** Años con compras registradas, incluido siempre el año en curso. */
    @GetMapping("/anios-disponibles")
    public ResponseEntity<List<Integer>> obtenerAnios() {
        return ResponseEntity.ok(reporteService.obtenerAniosDisponibles());
    }

    /** Reporte Mensual de Compras: 12 meses más la fila de totales anuales. */
    @GetMapping("/compras/mensual")
    public ResponseEntity<ReporteMensualWrapperDTO> obtenerReporteMensual(
            @RequestParam(required = false) Integer anio) {
        return ResponseEntity.ok(reporteService.generarReporteMensual(anio));
    }

    /**
     * Subtotal comprado por proveedor y mes. Con {@code ordenarPorGastoDesc=true} ordena por
     * subtotal anual descendente; en caso contrario, por nombre.
     */
    @GetMapping("/compras/matriz-proveedores")
    public ResponseEntity<List<FilaMatrizProveedorDTO>> obtenerMatrizProveedores(
            @RequestParam(required = false) Integer anio,
            @RequestParam(defaultValue = "false") Boolean ordenarPorGastoDesc) {
        return ResponseEntity.ok(reporteService.generarMatrizProveedores(anio, ordenarPorGastoDesc));
    }
}
