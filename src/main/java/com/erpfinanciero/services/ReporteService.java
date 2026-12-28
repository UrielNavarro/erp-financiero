package com.erpfinanciero.services;

import com.erpfinanciero.dtos.reporte.FilaMatrizProveedorDTO;
import com.erpfinanciero.dtos.reporte.FilaReporteMensualDTO;
import com.erpfinanciero.dtos.reporte.ReporteMensualWrapperDTO;
import com.erpfinanciero.repositories.CompraRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reportes de compras mensual y por proveedor. La base de datos realiza las agregaciones y el
 * servicio las organiza para su presentación.
 *
 * <p>Solo se consideran compras activas, pagadas o pendientes. Las compras de proveedores dados de
 * baja siguen contando porque forman parte del historial.</p>
 */
@Service
@RequiredArgsConstructor
public class ReporteService {

    private final CompraRepository compraRepository;

    /** Reloj de negocio; determina el año en curso. */
    private final Clock reloj;

    /**
     * Años disponibles para los selectores, en orden descendente. Siempre incluye el año en curso
     * para permitir operar antes de que exista su primera compra.
     */
    @Transactional(readOnly = true)
    public List<Integer> obtenerAniosDisponibles() {
        List<Integer> anios = new ArrayList<>(compraRepository.obtenerAniosDisponibles());

        int anioActual = LocalDate.now(reloj).getYear();
        if (!anios.contains(anioActual)) {
            anios.add(anioActual);
            anios.sort(Comparator.reverseOrder());
        }

        return anios;
    }

    /**
     * Reporte de un año fiscal con 12 meses, aunque no tengan compras, y los totales anuales.
     *
     * @param anio Año fiscal; si es {@code null} se usa el año en curso.
     */
    @Transactional(readOnly = true)
    public ReporteMensualWrapperDTO generarReporteMensual(Integer anio) {
        int anioConsulta = resolverAnio(anio);

        List<FilaReporteMensualDTO> meses = new ArrayList<>();
        for (int mes = 1; mes <= 12; mes++) {
            FilaReporteMensualDTO fila = new FilaReporteMensualDTO();
            fila.setMes(mes);
            meses.add(fila);
        }

        // MySQL solo devuelve los meses con compras; cada resultado se coloca en su mes.
        for (Object[] resultado : compraRepository.obtenerReporteMensual(anioConsulta)) {
            int mes = ((Number) resultado[0]).intValue();
            FilaReporteMensualDTO fila = meses.get(mes - 1);

            fila.setCantidadCompras(((Number) resultado[1]).longValue());
            fila.setSubtotal(aBigDecimal(resultado[2]));
            fila.setIva(aBigDecimal(resultado[3]));
            fila.setTotalComprado(aBigDecimal(resultado[4]));
            fila.setComprasPendientes(((Number) resultado[5]).longValue());
            fila.setMontoPorPagar(aBigDecimal(resultado[6]));
        }

        FilaReporteMensualDTO totales = new FilaReporteMensualDTO();
        totales.setMes(0);
        for (FilaReporteMensualDTO fila : meses) {
            totales.setCantidadCompras(totales.getCantidadCompras() + fila.getCantidadCompras());
            totales.setSubtotal(totales.getSubtotal().add(fila.getSubtotal()));
            totales.setIva(totales.getIva().add(fila.getIva()));
            totales.setTotalComprado(totales.getTotalComprado().add(fila.getTotalComprado()));
            totales.setComprasPendientes(totales.getComprasPendientes() + fila.getComprasPendientes());
            totales.setMontoPorPagar(totales.getMontoPorPagar().add(fila.getMontoPorPagar()));
        }

        ReporteMensualWrapperDTO reporte = new ReporteMensualWrapperDTO();
        reporte.setMeses(meses);
        reporte.setTotales(totales);
        return reporte;
    }

    /**
     * Una fila por proveedor con compras en el año y su subtotal sin IVA por mes.
     *
     * <p>La consulta entrega los proveedores en orden alfabético. Al ordenar por gasto, la estabilidad
     * del ordenamiento conserva ese orden entre importes iguales.</p>
     *
     * @param anio                Año fiscal; si es {@code null} se usa el año en curso.
     * @param ordenarPorGastoDesc {@code true} para ordenar por subtotal anual descendente.
     */
    @Transactional(readOnly = true)
    public List<FilaMatrizProveedorDTO> generarMatrizProveedores(Integer anio, Boolean ordenarPorGastoDesc) {
        int anioConsulta = resolverAnio(anio);

        // LinkedHashMap conserva el orden alfabético en el que llegan los proveedores desde la consulta.
        Map<Long, FilaMatrizProveedorDTO> filasPorProveedor = new LinkedHashMap<>();

        for (Object[] resultado : compraRepository.obtenerMatrizProveedores(anioConsulta)) {
            Long proveedorId = ((Number) resultado[0]).longValue();
            String proveedorNombre = (String) resultado[1];
            int mes = ((Number) resultado[2]).intValue();
            BigDecimal subtotalDelMes = aBigDecimal(resultado[3]);

            FilaMatrizProveedorDTO fila = filasPorProveedor.get(proveedorId);
            if (fila == null) {
                fila = new FilaMatrizProveedorDTO();
                fila.setProveedorId(proveedorId);
                fila.setProveedorNombre(proveedorNombre);
                filasPorProveedor.put(proveedorId, fila);
            }

            fila.getGastosMensuales()[mes - 1] = subtotalDelMes;
            fila.setGastoTotalAnual(fila.getGastoTotalAnual().add(subtotalDelMes));
        }

        List<FilaMatrizProveedorDTO> matriz = new ArrayList<>(filasPorProveedor.values());

        if (Boolean.TRUE.equals(ordenarPorGastoDesc)) {
            matriz.sort(Comparator.comparing(FilaMatrizProveedorDTO::getGastoTotalAnual).reversed());
        }

        return matriz;
    }

    // --- MÉTODOS DE APOYO INTERNO --- //

    /**
     * Usa el año en curso, según la zona de negocio, cuando no se especifica uno.
     */
    private int resolverAnio(Integer anio) {
        if (anio != null) {
            return anio;
        }
        return LocalDate.now(reloj).getYear();
    }

    /**
     * Normaliza el resultado de una suma, que según la consulta puede llegar con distintos tipos
     * numéricos o nulo.
     */
    private BigDecimal aBigDecimal(Object valor) {
        if (valor == null) {
            return BigDecimal.ZERO;
        }
        if (valor instanceof BigDecimal monto) {
            return monto;
        }
        return new BigDecimal(valor.toString());
    }
}
