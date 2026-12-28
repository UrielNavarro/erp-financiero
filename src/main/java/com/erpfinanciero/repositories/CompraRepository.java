package com.erpfinanciero.repositories;

import com.erpfinanciero.model.entities.Compra;
import com.erpfinanciero.model.entities.Proveedor;
import com.erpfinanciero.model.enums.Estatus;
import com.erpfinanciero.model.enums.FormaPago;
import com.erpfinanciero.model.enums.MetodoPago;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Consultas sobre la tabla {@code compras}, incluidas las agregaciones de los reportes. Las
 * reglas de negocio residen en los servicios.
 */
@Repository
public interface CompraRepository extends JpaRepository<Compra, Long> {

    /** Busca una compra por id, ignorando las eliminadas lógicamente. */
    Optional<Compra> findByIdAndActivoTrue(Long id);

    /**
     * Sustenta la unicidad de folio por proveedor. Las compras eliminadas no cuentan, por lo que su
     * folio puede reutilizarse.
     */
    boolean existsByProveedorAndFolioAndActivoTrue(Proveedor proveedor, String folio);

    /**
     * Búsqueda paginada de compras activas. Cada filtro nulo se ignora, de modo que una sola
     * consulta cubre todas las combinaciones.
     *
     * <p>{@code @EntityGraph} carga el proveedor en la misma consulta para evitar el problema N+1. El
     * orden lo define el {@code Pageable}.</p>
     *
     * @param texto Texto a buscar en folio o RFC del emisor, o {@code null}.
     */
    @EntityGraph(attributePaths = "proveedor")
    @Query("SELECT c FROM Compra c WHERE c.activo = true " +
            "AND (:texto IS NULL OR LOWER(c.folio) LIKE LOWER(CONCAT('%', :texto, '%')) OR LOWER(c.rfcEmisor) LIKE LOWER(CONCAT('%', :texto, '%'))) " +
            "AND (:estatus IS NULL OR c.estatus = :estatus) " +
            "AND (:proveedorId IS NULL OR c.proveedor.id = :proveedorId) " +
            "AND (:metodoPago IS NULL OR c.detallePago.metodoPago = :metodoPago) " +
            "AND (:formaPago IS NULL OR c.detallePago.formaPago = :formaPago) " +
            "AND (:anio IS NULL OR FUNCTION('YEAR', c.fechaEmision) = :anio) " +
            "AND (:mes IS NULL OR FUNCTION('MONTH', c.fechaEmision) = :mes)")
    Page<Compra> buscarCompras(
            @Param("texto") String texto,
            @Param("estatus") Estatus estatus,
            @Param("proveedorId") Long proveedorId,
            @Param("metodoPago") MetodoPago metodoPago,
            @Param("formaPago") FormaPago formaPago,
            @Param("anio") Integer anio,
            @Param("mes") Integer mes,
            Pageable pageable);

    /**
     * Totales mensuales de compras pagadas y pendientes. La agregación se delega en la base de
     * datos para no cargar todas las compras en memoria.
     *
     * @param anio Año fiscal.
     * @return Una fila por mes con actividad: mes, cantidad, subtotal, IVA, total, número de
     *         pendientes y monto por pagar.
     */
    @Query("SELECT FUNCTION('MONTH', c.fechaEmision) AS mes, COUNT(c), " +
            "SUM(c.detalleFinanciero.subtotal), SUM(c.detalleFinanciero.montoIva), SUM(c.detalleFinanciero.total), " +
            "SUM(CASE WHEN c.estatus = com.erpfinanciero.model.enums.Estatus.PENDIENTE THEN 1 ELSE 0 END), " +
            "SUM(CASE WHEN c.estatus = com.erpfinanciero.model.enums.Estatus.PENDIENTE THEN c.detalleFinanciero.total ELSE 0.0 END) " +
            "FROM Compra c WHERE c.activo = true AND FUNCTION('YEAR', c.fechaEmision) = :anio " +
            "AND c.estatus IN (com.erpfinanciero.model.enums.Estatus.PAGADA, com.erpfinanciero.model.enums.Estatus.PENDIENTE) " +
            "GROUP BY FUNCTION('MONTH', c.fechaEmision) ORDER BY mes ASC")
    List<Object[]> obtenerReporteMensual(@Param("anio") Integer anio);

    /**
     * Subtotal (sin IVA) por proveedor y mes de las compras pagadas y pendientes, con el nombre
     * actual del proveedor.
     *
     * @param anio Año fiscal.
     */
    @Query("SELECT c.proveedor.id, c.proveedor.nombre, FUNCTION('MONTH', c.fechaEmision) AS mes, " +
            "SUM(c.detalleFinanciero.subtotal) " +
            "FROM Compra c WHERE c.activo = true AND FUNCTION('YEAR', c.fechaEmision) = :anio " +
            "AND c.estatus IN (com.erpfinanciero.model.enums.Estatus.PAGADA, com.erpfinanciero.model.enums.Estatus.PENDIENTE) " +
            "GROUP BY c.proveedor.id, c.proveedor.nombre, FUNCTION('MONTH', c.fechaEmision) " +
            "ORDER BY c.proveedor.nombre ASC, mes ASC")
    List<Object[]> obtenerMatrizProveedores(@Param("anio") Integer anio);

    /**
     * Años con compras activas, del más reciente al más antiguo.
     */
    @Query("SELECT DISTINCT FUNCTION('YEAR', c.fechaEmision) FROM Compra c WHERE c.activo = true ORDER BY FUNCTION('YEAR', c.fechaEmision) DESC")
    List<Integer> obtenerAniosDisponibles();
}
